package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.entity.Notification;
import com.example.mapper.NotificationMapper;
import com.example.security.AuthService;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

// 站内通知：业务事件统一调 send 生成；查询与已读只看当前登录身份。
@Service
public class NotificationService {
    private final NotificationMapper mapper;

    public NotificationService(NotificationMapper mapper) {
        this.mapper = mapper;
    }

    public void send(long userId, String type, Long orderId, String content) {
        Notification n = new Notification();
        n.userId = userId;
        n.type = type;
        n.orderId = orderId;
        n.content = content;
        mapper.insert(n);
    }

    public List<Notification> list(AuthService.Actor actor) {
        return mapper.selectList(new QueryWrapper<Notification>()
            .eq("user_id", actor.id())
            .orderByDesc("id")
            .last("LIMIT 50"));
    }

    public Map<String, Long> unreadCount(AuthService.Actor actor) {
        return Map.of("count", mapper.selectCount(new QueryWrapper<Notification>()
            .eq("user_id", actor.id())
            .eq("read_flag", 0)));
    }

    // 条件里带 user_id：别人的通知一条也更新不到，rows=0 即无权或不存在。
    public Notification markRead(AuthService.Actor actor, long id) {
        int rows = mapper.update(null, new UpdateWrapper<Notification>()
            .eq("id", id)
            .eq("user_id", actor.id())
            .set("read_flag", 1));
        if (rows != 1) {
            throw new ResponseStatusException(NOT_FOUND, "通知不存在");
        }
        return mapper.selectById(id);
    }

    public Map<String, Integer> markAllRead(AuthService.Actor actor) {
        int rows = mapper.update(null, new UpdateWrapper<Notification>()
            .eq("user_id", actor.id())
            .eq("read_flag", 0)
            .set("read_flag", 1));
        return Map.of("updated", rows);
    }
}
