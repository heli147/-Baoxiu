package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.entity.Notification;
import com.example.mapper.AppUserMapper;
import com.example.mapper.NotificationMapper;
import com.example.security.AuthService;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * 站内通知服务：业务事件统一调用 send 生成通知；查询与已读操作都只针对当前登录身份。
 */
@Service
public class NotificationService {
    /** 通知表访问入口。 */
    private final NotificationMapper mapper;
    /** 用户表访问入口，用于跳过已不存在的通知接收人。 */
    private final AppUserMapper userMapper;

    /** 构造并注入通知 Mapper。 */
    public NotificationService(NotificationMapper mapper, AppUserMapper userMapper) {
        this.mapper = mapper;
        this.userMapper = userMapper;
    }

    /**
     * 生成一条站内通知：type 为通知类型（如 CLAIMED / STARTED / COMMENT），
     * orderId 可为空（表示与具体工单无关），content 为展示给用户的正文。
     */
    public void send(long userId, String type, Long orderId, String content) {
        // 历史工单可能引用了已删除的账号；此时不能因为通知外键失败而回滚整个派单事务。
        if (userMapper.selectById(userId) == null) {
            return;
        }
        Notification n = new Notification();
        n.userId = userId;
        n.type = type;
        n.orderId = orderId;
        n.content = content;
        mapper.insert(n);
    }

    /** 查询当前用户最近 50 条通知，按 id 倒序（最新在前）。 */
    public List<Notification> list(AuthService.Actor actor) {
        return mapper.selectList(new QueryWrapper<Notification>()
            .eq("user_id", actor.id())
            .orderByDesc("id")
            .last("LIMIT 50"));
    }

    /** 统计当前用户的未读通知数量，返回 {count: n}。 */
    public Map<String, Long> unreadCount(AuthService.Actor actor) {
        return Map.of("count", mapper.selectCount(new QueryWrapper<Notification>()
            .eq("user_id", actor.id())
            .eq("read_flag", 0)));
    }

    /**
     * 把指定通知标记为已读；条件里带 user_id，别人的通知一条也更新不到，rows=0 即无权或不存在。
     */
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

    /** 把当前用户的全部未读通知标记为已读，返回实际更新的条数 {updated: n}。 */
    public Map<String, Integer> markAllRead(AuthService.Actor actor) {
        int rows = mapper.update(null, new UpdateWrapper<Notification>()
            .eq("user_id", actor.id())
            .eq("read_flag", 0)
            .set("read_flag", 1));
        return Map.of("updated", rows);
    }
}
