package com.example.security;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/**
 * 课堂复现用的预置身份解析器：把 X-Demo-Key 请求头映射为固定的学生 / 维修员身份。
 *
 * <p>仅用于实验一 / 实验二的验收兼容，可通过 {@code demo.classroom.enabled=false} 关闭。</p>
 */
@Component
public class DemoIdentity {
    /** 本机课堂复现用的预置凭据。身份和角色由服务器从凭据映射得到。 */
    private final Map<String, AuthService.Actor> actors = Map.of(
        "student-101", new AuthService.Actor(101, AuthService.Role.STUDENT, "学生 101"),
        "student-102", new AuthService.Actor(102, AuthService.Role.STUDENT, "学生 102"),
        "worker-201", new AuthService.Actor(201, AuthService.Role.WORKER, "维修员 201"),
        "worker-202", new AuthService.Actor(202, AuthService.Role.WORKER, "维修员 202")
    );

    /** 课堂凭据开关：默认开启以兼容实验一/实验二验收；生产环境把 demo.classroom.enabled 设为 false 即可关闭。 */
    private final boolean enabled;

    /** 读取课堂凭据开关配置 */
    public DemoIdentity(@Value("${demo.classroom.enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 根据课堂凭据 key 解析身份。
     *
     * @param key 请求头 X-Demo-Key 的值
     * @return 对应的 Actor
     * @throws ResponseStatusException 凭据被关闭或无效时返回 401
     */
    public AuthService.Actor resolve(String key) {
        if (!enabled) {
            throw new ResponseStatusException(UNAUTHORIZED, "课堂凭据已关闭，请使用账号密码登录");
        }
        AuthService.Actor actor = key == null ? null : actors.get(key);
        if (actor == null) throw new ResponseStatusException(UNAUTHORIZED, "请输入有效的课堂凭据");
        return actor;
    }
}
