package com.example.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.dto.AdminUserView;
import com.example.dto.AuthResponse;
import com.example.dto.LoginRequest;
import com.example.dto.PasswordRequest;
import com.example.dto.ProfileResponse;
import com.example.dto.RegisterRequest;
import com.example.dto.UpdateProfileRequest;
import com.example.entity.AppUser;
import com.example.entity.UserSession;
import com.example.entity.WorkerSkill;
import com.example.mapper.AppUserMapper;
import com.example.mapper.UserSessionMapper;
import com.example.mapper.WorkerSkillMapper;
import com.example.service.RepairSkills;
import com.example.entity.WorkOrder.Category;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/**
 * 账号体系服务：注册 / 登录（发令牌）/ 退出；请求头 Authorization: Bearer &lt;token&gt; 解析当前用户。
 * <p>
 * 密码使用 BCrypt 加盐哈希；令牌保存在 user_session 表中，超过有效期后自动失效，并在登录时清理过期会话。
 * </p>
 */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** 系统支持的三种角色：报修学生、维修员、管理员。 */
    public enum Role { STUDENT, WORKER, ADMIN }
    /** 从请求中解析出的当前操作者：账号编号、角色与显示名。 */
    public record Actor(long id, Role role, String name) {}

    /** 账号表访问入口。 */
    private final AppUserMapper userMapper;
    /** 登录会话表访问入口（令牌即主键）。 */
    private final UserSessionMapper sessionMapper;
    /** 维修员擅长类别表访问入口。 */
    private final WorkerSkillMapper skillMapper;
    private final RepairSkills catalog;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    /** 登录令牌有效期（小时），默认 24 小时，可通过 auth.session.ttl-hours 配置。 */
    private final long sessionTtlHours;

    /**
     * 构造并注入各个 Mapper；令牌有效期配置为非正数时回退为 24 小时。
     */
    public AuthService(AppUserMapper userMapper, UserSessionMapper sessionMapper,
                       WorkerSkillMapper skillMapper, RepairSkills catalog,
                       @Value("${auth.session.ttl-hours:24}") long sessionTtlHours) {
        this.userMapper = userMapper;
        this.sessionMapper = sessionMapper;
        this.skillMapper = skillMapper;
        this.catalog = catalog;
        this.sessionTtlHours = sessionTtlHours > 0 ? sessionTtlHours : 24;
    }

    @Transactional
    public AuthResponse register(RegisterRequest input) {
        if (input.role() == Role.ADMIN) {
            throw new ResponseStatusException(BAD_REQUEST, "管理员账号由系统预置，不能注册");
        }
        boolean hasSkills = input.skills() != null && !input.skills().isEmpty();
        boolean hasNote = input.skillNote() != null && !input.skillNote().isBlank();
        // 只有维修员角色才允许携带擅长类别 / 补充说明，其他角色传了直接拒绝。
        if (input.role() != Role.WORKER && (hasSkills || hasNote)) {
            throw new ResponseStatusException(BAD_REQUEST, "只有维修员账号可以设置擅长类别");
        }
        List<String> other = otherSkills(input.skills(), input.skillNote());
        AppUser user = new AppUser();
        user.username = input.username().strip();
        user.passwordHash = passwordEncoder.encode(input.password());
        user.role = input.role().name();
        user.displayName = (input.displayName() == null || input.displayName().isBlank())
            ? user.username : input.displayName().strip();
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // username 列有唯一索引，重复注册由数据库兜底判重。
            throw new ResponseStatusException(CONFLICT, "用户名已被注册");
        }
        if (input.skills() != null) {
            // 去重后逐个写入 worker_skill 表，忽略客户端传入的重复项。
            List<String> distinct = input.skills().stream().map(Enum::name).distinct().toList();
            for (String category : distinct) {
                WorkerSkill skill = new WorkerSkill();
                skill.userId = user.id;
                skill.category = category;
                skillMapper.insert(skill);
            }
        }
        if (!other.isEmpty()) catalog.replaceWorkerSkills(user.id, other);
        log.info("新账号注册成功: username={}, role={}", user.username, user.role);
        return openSession(user);
    }

    /**
     * 登录：校验用户名与密码，账号被管理员禁用时返回 403，成功后签发新的会话令牌。
     */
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

    /**
     * 退出登录：删除请求头令牌对应的会话记录；令牌缺失或已失效时静默忽略。
     */
    public void logout(String header) {
        String token = stripBearer(header);
        if (token != null && !token.isBlank()) {
            sessionMapper.deleteById(token);
        }
    }

    /**
     * 解析请求头得到当前登录用户：未携带令牌、令牌无效、会话已过期、账号不存在均返回 401；
     * 账号被管理员禁用返回 403。
     */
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

    /** 校验当前操作者是否为指定角色，不是则返回 403。 */
    public void require(Actor actor, Role role) {
        if (actor.role() != role) throw new ResponseStatusException(FORBIDDEN, "当前角色无此操作权限");
    }

    /** 查询全部维修员账号，按编号升序排列（用于评分榜）。 */
    public List<Actor> workers() {
        return userMapper.selectList(new QueryWrapper<AppUser>().eq("role", "WORKER")).stream()
            .map(u -> new Actor(u.id, Role.WORKER, u.displayName))
            .sorted(Comparator.comparingLong(Actor::id))
            .toList();
    }

    /** 管理员查看账号列表（不含密码哈希）；维修员附带擅长类别。 */
    public List<AdminUserView> listUsers(Actor actor) {
        require(actor, Role.ADMIN);
        return userMapper.selectList(new QueryWrapper<AppUser>().orderByAsc("id")).stream()
            .map(u -> toView(u))
            .toList();
    }

    /** 把账号实体转换为管理员视图对象，维修员额外查询擅长类别。 */
    private AdminUserView toView(AppUser u) {
        boolean isWorker = "WORKER".equals(u.role);
        List<String> skills = isWorker ? skillsOf(u.id) : List.of();
        return new AdminUserView(u.id, u.username, u.role, u.displayName,
            Boolean.TRUE.equals(u.enabled), u.createdAt, skills, isWorker ? skillNoteOf(u.id) : null);
    }

    /** 查询某账号的擅长类别，按字典序返回。 */
    public List<String> skillsOf(long userId) {
        return skillMapper.selectList(new QueryWrapper<WorkerSkill>().eq("user_id", userId)).stream()
            .map(s -> s.category)
            .sorted()
            .toList();
    }

    /** 查询某账号的擅长补充说明；账号不存在时返回 null。 */
    public String skillNoteOf(long userId) {
        List<String> names = catalog.names(userId);
        return names.isEmpty() ? null : String.join("、", names);
    }

    /** 管理员启用 / 禁用账号；不能禁用当前登录的管理员自己。 */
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
        return toView(user);
    }

    // 个人中心：修改显示名；维修员可同时更新擅长类别与补充说明（非维修员忽略技能字段）。
    @Transactional
    public ProfileResponse updateProfile(Actor actor, UpdateProfileRequest input) {
        AppUser user = userMapper.selectById(actor.id());
        if (user == null) {
            throw new ResponseStatusException(NOT_FOUND, "账号不存在");
        }
        String displayName = input.displayName().strip();
        boolean isWorker = "WORKER".equals(user.role);
        List<String> other = isWorker ? otherSkills(input.skills(), input.skillNote()) : List.of();
        userMapper.update(null, new UpdateWrapper<AppUser>()
            .eq("id", user.id)
            .set("display_name", displayName)
            .set("skill_note", null));
        if (isWorker) {
            skillMapper.delete(new QueryWrapper<WorkerSkill>().eq("user_id", user.id));
            if (input.skills() != null) {
                List<String> distinct = input.skills().stream().map(Enum::name).distinct().toList();
                for (String category : distinct) {
                    WorkerSkill skill = new WorkerSkill();
                    skill.userId = user.id;
                    skill.category = category;
                    skillMapper.insert(skill);
                }
            }
            catalog.replaceWorkerSkills(user.id, other);
        }
        return new ProfileResponse(user.id, user.username, user.role, displayName,
            isWorker ? skillsOf(user.id) : List.of(), isWorker ? skillNoteOf(user.id) : null);
    }

    private List<String> otherSkills(List<Category> categories, String note) {
        if (categories == null || !categories.contains(Category.OTHER)) return List.of();
        List<String> labels = catalog.parse(note);
        if (labels.isEmpty()) throw new ResponseStatusException(BAD_REQUEST, "勾选其他后至少添加一项维修技能");
        return labels;
    }

    /**
     * 修改密码：校验原密码且新旧密码不能相同；成功后该账号全部会话失效，需重新登录。
     */
    public Map<String, Object> changePassword(Actor actor, PasswordRequest input) {
        AppUser user = userMapper.selectById(actor.id());
        if (user == null) {
            throw new ResponseStatusException(NOT_FOUND, "账号不存在");
        }
        if (!passwordMatches(user, input.oldPassword())) {
            throw new ResponseStatusException(BAD_REQUEST, "原密码不正确");
        }
        if (input.oldPassword().equals(input.newPassword())) {
            throw new ResponseStatusException(BAD_REQUEST, "新密码不能与原密码相同");
        }
        userMapper.update(null, new UpdateWrapper<AppUser>()
            .eq("id", user.id)
            .set("password_hash", passwordEncoder.encode(input.newPassword())));
        sessionMapper.delete(new QueryWrapper<UserSession>().eq("user_id", user.id));
        log.info("账号 {} 修改了密码，全部会话已失效", user.username);
        return Map.of("status", 200, "message", "密码已修改，请重新登录");
    }

    /**
     * 创建新会话：先清理已过期的会话，再用 UUID 生成令牌写入 user_session，
     * 返回包含令牌、角色与擅长类别的登录响应。
     */
    private AuthResponse openSession(AppUser user) {
        // 顺手清理已经过期的会话，避免 user_session 无限增长。
        sessionMapper.delete(new QueryWrapper<UserSession>().lt("created_at", expireCutoff()));
        UserSession session = new UserSession();
        session.token = UUID.randomUUID().toString();
        session.userId = user.id;
        sessionMapper.insert(session);
        return new AuthResponse(session.token, user.id, user.username, user.role,
            user.displayName, skillsOf(user.id), "WORKER".equals(user.role) ? skillNoteOf(user.id) : null);
    }

    /** 计算会话过期分界时间：当前时间往前推 sessionTtlHours 小时。 */
    private LocalDateTime expireCutoff() {
        return LocalDateTime.now().minusHours(sessionTtlHours);
    }

    /**
     * 校验密码：支持 BCrypt 哈希，同时兼容历史上未加盐的 SHA-256(用户名:密码) 哈希；
     * 旧哈希验证通过后会自动升级为 BCrypt 存储。
     */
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

    /** 旧版哈希算法（SHA-256(用户名:密码)），仅用于兼容旧密码升级。 */
    private static String legacyHash(String username, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((username + ":" + password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** 去掉请求头中的 "Bearer " 前缀并去除首尾空白；空请求头返回 null。 */
    private static String stripBearer(String header) {
        if (header == null) return null;
        String t = header.trim();
        if (t.regionMatches(true, 0, "Bearer ", 0, 7)) t = t.substring(7).trim();
        return t;
    }
}
