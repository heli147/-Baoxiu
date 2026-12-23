package com.example.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.dto.AdminUserView;
import com.example.dto.AuthResponse;
import com.example.dto.LoginRequest;
import com.example.dto.RegisterRequest;
import com.example.entity.AppUser;
import com.example.entity.UserSession;
import com.example.mapper.AppUserMapper;
import com.example.mapper.UserSessionMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

// 账号体系：注册 / 登录（发令牌）/ 退出；请求头 Authorization: Bearer <token> 解析当前用户。
// 密码使用 BCrypt 加盐哈希；令牌在 user_session 中保存，超过有效期后自动失效并在登录时清理。
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    public enum Role { STUDENT, WORKER, ADMIN }
    public record Actor(long id, Role role, String name) {}

    private final AppUserMapper userMapper;
    private final UserSessionMapper sessionMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final long sessionTtlHours;

    public AuthService(AppUserMapper userMapper, UserSessionMapper sessionMapper,
                       @Value("${auth.session.ttl-hours:24}") long sessionTtlHours) {
        this.userMapper = userMapper;
        this.sessionMapper = sessionMapper;
        this.sessionTtlHours = sessionTtlHours > 0 ? sessionTtlHours : 24;
    }

    public AuthResponse register(RegisterRequest input) {
        if (input.role() == Role.ADMIN) {
            throw new ResponseStatusException(BAD_REQUEST, "管理员账号由系统预置，不能注册");
        }
        AppUser user = new AppUser();
        user.username = input.username().strip();
        user.passwordHash = passwordEncoder.encode(input.password());
        user.role = input.role().name();
        user.displayName = (input.displayName() == null || input.displayName().isBlank())
            ? user.username : input.displayName().strip();
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(CONFLICT, "用户名已被注册");
        }
        log.info("新账号注册成功: username={}, role={}", user.username, user.role);
        return openSession(user);
    }

    public AuthResponse login(LoginRequest input) {
        String username = input.username().strip();
        AppUser user = userMapper.selectOne(new QueryWrapper<AppUser>().eq("username", username));
        if (user == null || !passwordMatches(user, input.password())) {
            log.warn("登录失败: username={}", username);
            throw new ResponseStatusException(UNAUTHORIZED, "用户名或密码错误");
        }
        if (!Boolean.TRUE.equals(user.enabled)) {
            throw new ResponseStatusException(FORBIDDEN, "账号已被管理员禁用");
        }
        return openSession(user);
    }

    public void logout(String header) {
        String token = stripBearer(header);
        if (token != null && !token.isBlank()) {
            sessionMapper.deleteById(token);
        }
    }

    // 解析请求头得到当前登录用户；无效、已退出或已过期 → 401。
    public Actor resolve(String header) {
        String token = stripBearer(header);
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(UNAUTHORIZED, "请先登录");
        }
        UserSession session = sessionMapper.selectById(token);
        if (session == null) {
            throw new ResponseStatusException(UNAUTHORIZED, "登录已失效，请重新登录");
        }
        if (session.createdAt != null && session.createdAt.isBefore(expireCutoff())) {
            sessionMapper.deleteById(token);
            throw new ResponseStatusException(UNAUTHORIZED, "登录已过期，请重新登录");
        }
        AppUser user = userMapper.selectById(session.userId);
        if (user == null) {
            throw new ResponseStatusException(UNAUTHORIZED, "账号不存在");
        }
        if (!Boolean.TRUE.equals(user.enabled)) {
            throw new ResponseStatusException(FORBIDDEN, "账号已被管理员禁用");
        }
        return new Actor(user.id, Role.valueOf(user.role), user.displayName);
    }

    public void require(Actor actor, Role role) {
        if (actor.role() != role) throw new ResponseStatusException(FORBIDDEN, "当前角色无此操作权限");
    }

    // 全部维修员账号，按编号升序（用于评分榜）。
    public List<Actor> workers() {
        return userMapper.selectList(new QueryWrapper<AppUser>().eq("role", "WORKER")).stream()
            .map(u -> new Actor(u.id, Role.WORKER, u.displayName))
            .sorted(Comparator.comparingLong(Actor::id))
            .toList();
    }

    // 管理员：账号列表（不含密码哈希）。
    public List<AdminUserView> listUsers(Actor actor) {
        require(actor, Role.ADMIN);
        return userMapper.selectList(new QueryWrapper<AppUser>().orderByAsc("id")).stream()
            .map(u -> new AdminUserView(u.id, u.username, u.role, u.displayName,
                Boolean.TRUE.equals(u.enabled), u.createdAt))
            .toList();
    }

    // 管理员：启用/禁用账号；不能禁用自己。
    public AdminUserView setEnabled(Actor actor, long userId, boolean enabled) {
        require(actor, Role.ADMIN);
        if (actor.id() == userId && !enabled) {
            throw new ResponseStatusException(BAD_REQUEST, "不能禁用当前登录的管理员自己");
        }
        AppUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new ResponseStatusException(NOT_FOUND, "账号不存在");
        }
        userMapper.update(null, new UpdateWrapper<AppUser>()
            .eq("id", userId)
            .set("enabled", enabled ? 1 : 0));
        user.enabled = enabled;
        return new AdminUserView(user.id, user.username, user.role, user.displayName, enabled, user.createdAt);
    }

    private AuthResponse openSession(AppUser user) {
        // 顺手清理已经过期的会话，避免 user_session 无限增长。
        sessionMapper.delete(new QueryWrapper<UserSession>().lt("created_at", expireCutoff()));
        UserSession session = new UserSession();
        session.token = UUID.randomUUID().toString();
        session.userId = user.id;
        sessionMapper.insert(session);
        return new AuthResponse(session.token, user.id, user.username, user.role, user.displayName);
    }

    private LocalDateTime expireCutoff() {
        return LocalDateTime.now().minusHours(sessionTtlHours);
    }

    // 支持 BCrypt 哈希；同时兼容历史上未加盐的 SHA-256(用户名:密码) 哈希，验证通过后自动升级为 BCrypt。
    private boolean passwordMatches(AppUser user, String rawPassword) {
        String stored = user.passwordHash;
        if (stored == null || stored.isBlank()) {
            return false;
        }
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        boolean legacyOk = MessageDigest.isEqual(
            legacyHash(user.username, rawPassword).getBytes(StandardCharsets.UTF_8),
            stored.getBytes(StandardCharsets.UTF_8));
        if (legacyOk) {
            String upgraded = passwordEncoder.encode(rawPassword);
            userMapper.update(null, new UpdateWrapper<AppUser>().eq("id", user.id).set("password_hash", upgraded));
            user.passwordHash = upgraded;
            log.info("账号 {} 的密码哈希已从旧版 SHA-256 自动升级为 BCrypt", user.username);
        }
        return legacyOk;
    }

    // 旧版哈希，仅用于兼容升级。
    private static String legacyHash(String username, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((username + ":" + password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String stripBearer(String header) {
        if (header == null) return null;
        String t = header.trim();
        if (t.regionMatches(true, 0, "Bearer ", 0, 7)) t = t.substring(7).trim();
        return t;
    }
}