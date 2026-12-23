package com.example.security;

import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Component
public class DemoIdentity {
    public enum Role { STUDENT, WORKER, ADMIN }
    public record Actor(long id, Role role, String name) {}

    // 本机课堂复现用的预置凭据。身份和角色由服务器从凭据映射得到。
    // 实验二在两名学生的基础上新增两名维修员：worker-201→201 WORKER、worker-202→202 WORKER。
    private final Map<String, Actor> actors = Map.of(
        "student-101", new Actor(101, Role.STUDENT, "学生 101"),
        "student-102", new Actor(102, Role.STUDENT, "学生 102"),
        "worker-201", new Actor(201, Role.WORKER, "维修员 201"),
        "worker-202", new Actor(202, Role.WORKER, "维修员 202")
    );

    public Actor resolve(String key) {
        Actor actor = key == null ? null : actors.get(key);
        if (actor == null) throw new ResponseStatusException(UNAUTHORIZED, "请输入有效的课堂凭据");
        return actor;
    }

    public void require(Actor actor, Role role) {
        if (actor.role() != role) throw new ResponseStatusException(FORBIDDEN, "当前角色无此操作权限");
    }

}