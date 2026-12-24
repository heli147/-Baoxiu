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

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock AppUserMapper userMapper;
    @Mock UserSessionMapper sessionMapper;
    @Mock WorkerSkillMapper skillMapper;

    AuthService auth;

    @BeforeEach
    void setUp() {
        auth = new AuthService(userMapper, sessionMapper, skillMapper, org.mockito.Mockito.mock(RepairSkills.class), 24);
    }

    @Test
    void register_storesBcryptHash_notPlainText() {
        when(userMapper.insert(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.id = 1L;
            return 1;
        });

        AuthResponse res = auth.register(new RegisterRequest(
            "xiaoming", "secret123", AuthService.Role.STUDENT, "小明", null, null));

        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).insert(captor.capture());
        String stored = captor.getValue().passwordHash;
        assertNotEquals("secret123", stored);
        assertTrue(stored.startsWith("$2a$"));
        assertTrue(new BCryptPasswordEncoder().matches("secret123", stored));
        assertEquals("STUDENT", res.role());
        assertTrue(res.token() != null && res.token().length() == 36);
    }

    @Test
    void register_adminRole_rejected() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.register(new RegisterRequest(
                "hacker", "secret123", AuthService.Role.ADMIN, "黑客", null, null)));
        assertEquals(400, ex.getStatusCode().value());
        verify(userMapper, never()).insert(any(AppUser.class));
    }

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

    @Test
    void login_withWrongPassword_returns401() {
        AppUser admin = user(1L, "admin", new BCryptPasswordEncoder().encode("admin123"), "ADMIN", true);
        when(userMapper.selectOne(any())).thenReturn(admin);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.login(new LoginRequest("admin", "wrong")));

        assertEquals(401, ex.getStatusCode().value());
        verify(sessionMapper, never()).insert(any(UserSession.class));
    }

    @Test
    void login_withLegacySha256Hash_succeedsAndUpgradesToBcrypt() throws Exception {
        String legacy = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest("admin:admin123".getBytes(StandardCharsets.UTF_8)));
        AppUser admin = user(1L, "admin", legacy, "ADMIN", true);
        when(userMapper.selectOne(any())).thenReturn(admin);

        AuthResponse res = auth.login(new LoginRequest("admin", "admin123"));

        assertEquals("admin", res.username());
        assertTrue(admin.passwordHash.startsWith("$2a$"), "旧哈希应自动升级为 BCrypt");
        verify(userMapper).update(isNull(), any());
    }

    @Test
    void login_disabledAccount_returns403() {
        AppUser disabled = user(2L, "tom", new BCryptPasswordEncoder().encode("secret123"), "STUDENT", false);
        when(userMapper.selectOne(any())).thenReturn(disabled);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> auth.login(new LoginRequest("tom", "secret123")));
        assertEquals(403, ex.getStatusCode().value());
    }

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

    @Test
    void resolve_missingToken_returns401() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> auth.resolve(null));
        assertEquals(401, ex.getStatusCode().value());
    }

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