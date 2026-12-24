package com.example.controller;

import com.example.entity.Notification;
import com.example.security.AuthService;
import com.example.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/**
 * 站内消息通知接口：列表、未读数、标记已读与全部已读。
 */
@Tag(name = "消息通知", description = "站内通知：列表、未读数、标记已读")
@RestController
@RequestMapping("/api/notifications")
@SecurityRequirement(name = "token")
public class NotificationController {
    private final NotificationService notifications;

    /** 注入通知服务 */
    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    /** 当前用户的通知列表（id 降序，最多 50 条） */
    @GetMapping
    @Operation(summary = "我的通知列表（id 降序，最多 50 条）")
    List<Notification> list(@Parameter(hidden = true) AuthService.Actor actor) {
        return notifications.list(actor);
    }

    /** 当前用户的未读通知数量 */
    @GetMapping("/unread-count")
    @Operation(summary = "我的未读通知数")
    Map<String, Long> unreadCount(@Parameter(hidden = true) AuthService.Actor actor) {
        return notifications.unreadCount(actor);
    }

    /** 将指定通知标记为已读（只能操作自己的通知） */
    @PostMapping("/{id}/read")
    @Operation(summary = "标记单条通知已读")
    Notification read(@Parameter(hidden = true) AuthService.Actor actor,
                      @PathVariable("id") long id) {
        return notifications.markRead(actor, id);
    }

    /** 将当前用户所有未读通知标记为已读 */
    @PostMapping("/read-all")
    @Operation(summary = "我的通知全部标记已读")
    Map<String, Integer> readAll(@Parameter(hidden = true) AuthService.Actor actor) {
        return notifications.markAllRead(actor);
    }
}
