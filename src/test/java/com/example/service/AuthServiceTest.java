package com.example.service;

import com.example.dto.AuthResponse;
import com.example.dto.LoginRequest;
import com.example.dto.RegisterRequest;
import com.example.entity.AppUser;
import com.example.entity.UserSession;
import com.example.mapper.AppUserMapper;
import com.example.mapper.UserSessionMapper;
import com.example.mapper.WorkerSkillMapper;
import com.example.security.AuthService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AuthService 单元测试：覆盖注册、登录、token 解析三条主链路。
 *
 * <p>用 Mockito 模拟三个 Mapper，全程不连数据库，因此可以稳定验证鉴权规则本身：
 * 密码只以 BCrypt 形式落库、管理员角色不允许自助注册、历史 SHA-256 密码在登录时自动升级、
 * 禁用账号与过期 token 一律拒绝。</p>
 *
 * <p>命名约定：{@code 被测方法_场景_预期结果}，便于失败时快速定位。</p>
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock AppUserMapper userMapper;
    @Mock UserSessionMapper sessionMapper;
    @Mock WorkerSkillMapper skillMapper;

    AuthService auth;

    /** 每个用例执行前重建 AuthService，会话有效期固定为 24 小时，保证用例之间互不影响 */
    @BeforeEach
    void setUp() {
        auth = new AuthService(userMapper, sessionMapper, skillMapper, org.mockito.Mockito.mock(RepairSkills.class), 24);
    }

    /**
     * 注册：明文密码不得入库，写入的应是 BCrypt 哈希。
     *
     * <p>同时校验返回体里的角色为 STUDENT、token 是长度为 36 的 UUID 字符串。</p>
     */
    @Test
    void register_storesBcryptHash_notPlainText() {
        // 模拟插入后回填自增主键，返回值 1 表示影响一行
        when(userMapper.insert(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.id = 1L;
            return 1;
        });

        AuthResponse res = auth.register(new RegisterRequest(
            "xiaoming", "secret123", AuthService.Role.STUDENT, "小明", null, null));

        // 用 ArgumentCaptor 抓取真正传给 Mapper 的实体，检查落库的密码字段
        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).insert(captor.capture());
        String stored = captor.getValue().passwordHash;
        assertNotEquals("secret123", stored);
        assertTrue(stored.startsWith("$2a$"));
        assertTrue(new BCryptPasswordEncoder().matches("secret123", stored));
        assertEquals("STUDENT", res.role());
        assertTrue(res.token() != null && res.token().length() == 36);
    }

    /** 注册：请求里指定 ADMIN 角色应被拒绝（400），且不允许写库，防止越权提权 */
    @Test
    void register_adminRole_rejected() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.register(new RegisterRequest(
                "hacker", "secret123", AuthService.Role.ADMIN, "黑客", null, null)));
        assertEquals(400, ex.getStatusCode().value());
        verify(userMapper, never()).insert(any(AppUser.class));
    }

    /** 登录：密码已是 BCrypt 哈希时校验通过，返回 token 并写入会话表 */
    @Test
    void login_withBcryptPassword_succeeds() {
        String hash = new BCryptPasswordEncoder().encode("admin123");
        AppUser admin = user(1L, "admin", hash, "ADMIN", true);
        when(userMapper.selectOne(any())).thenReturn(admin);

        AuthResponse res = auth.login(new LoginRequest("admin", "admin123"));

        assertEquals("admin", res.username());
        assertTrue(res.token() != null);
        verify(sessionMapper).insert(any(UserSession.class));
    }

    /** 登录：密码错误返回 401，且不能创建会话（避免失败登录污染会话表） */
    @Test
    void login_withWrongPassword_returns401() {
        AppUser admin = user(1L, "admin", new BCryptPasswordEncoder().encode("admin123"), "ADMIN", true);
        when(userMapper.selectOne(any())).thenReturn(admin);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.login(new LoginRequest("admin", "wrong")));

        assertEquals(401, ex.getStatusCode().value());
        verify(sessionMapper, never()).insert(any(UserSession.class));
    }

    /**
     * 登录：兼容历史 SHA-256 密码，并在本次登录时静默升级为 BCrypt。
     *
     * <p>旧算法为 sha256("用户名:密码")，升级后应回写数据库。</p>
     */
    @Test
    void login_withLegacySha256Hash_succeedsAndUpgradesToBcrypt() throws Exception {
        // 按旧规则拼出 SHA-256 十六进制串，模拟早期数据
        String legacy = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest("admin:admin123".getBytes(StandardCharsets.UTF_8)));
        AppUser admin = user(1L, "admin", legacy, "ADMIN", true);
        when(userMapper.selectOne(any())).thenReturn(admin);

        AuthResponse res = auth.login(new LoginRequest("admin", "admin123"));

        assertEquals("admin", res.username());
        assertTrue(admin.passwordHash.startsWith("$2a$"), "旧哈希应自动升级为 BCrypt");
        verify(userMapper).update(isNull(), any());
    }

    /** 登录：账号被禁用返回 403，即使密码正确也不放行 */
    @Test
    void login_disabledAccount_returns403() {
        AppUser disabled = user(2L, "tom", new BCryptPasswordEncoder().encode("secret123"), "STUDENT", false);
        when(userMapper.selectOne(any())).thenReturn(disabled);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.login(new LoginRequest("tom", "secret123")));
        assertEquals(403, ex.getStatusCode().value());
    }

    /** 解析 token：会话有效时还原出当前用户身份（id 与角色） */
    @Test
    void resolve_validToken_returnsActor() {
        UserSession session = new UserSession();
        session.token = "token-1";
        session.userId = 5L;
        session.createdAt = LocalDateTime.now().minusMinutes(10);
        when(sessionMapper.selectById("token-1")).thenReturn(session);
        when(userMapper.selectById(5L)).thenReturn(user(5L, "li", "hash", "WORKER", true));

        AuthService.Actor actor = auth.resolve("Bearer token-1");

        assertEquals(5L, actor.id());
        assertEquals(AuthService.Role.WORKER, actor.role());
    }

    /** 解析 token：会话已超过 24 小时则返回 401，并顺手删除这条过期会话 */
    @Test
    void resolve_expiredToken_returns401AndDeletesSession() {
        UserSession expired = new UserSession();
        expired.token = "old-token";
        expired.userId = 5L;
        expired.createdAt = LocalDateTime.now().minusHours(25);
        when(sessionMapper.selectById("old-token")).thenReturn(expired);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.resolve("Bearer old-token"));

        assertEquals(401, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("过期"));
        verify(sessionMapper).deleteById("old-token");
    }

    /** 解析 token：请求头为空时直接 401，不产生任何查询副作用 */
    @Test
    void resolve_missingToken_returns401() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> auth.resolve(null));
        assertEquals(401, ex.getStatusCode().value());
    }

    /** 测试数据构造器：按参数拼出一个 AppUser，避免每个用例重复写 setter */
    private AppUser user(long id, String username, String hash, String role, boolean enabled) {
        AppUser u = new AppUser();
        u.id = id;
        u.username = username;
        u.passwordHash = hash;
        u.role = role;
        u.displayName = username;
        u.enabled = enabled;
        return u;
    }
}