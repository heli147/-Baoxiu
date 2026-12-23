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

@Tag(name = "消息通知", description = "站内通知：列表、未读数、标记已读")
@RestController
@RequestMapping("/api/notifications")
@SecurityRequirement(name = "token")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(summary = "我的通知列表（id 降序，最多 50 条）")
    List<Notification> list(@Parameter(hidden = true) AuthService.Actor actor) {
        return notifications.list(actor);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "我的未读通知数")
    Map<String, Long> unreadCount(@Parameter(hidden = true) AuthService.Actor actor) {
        return notifications.unreadCount(actor);
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "标记单条通知已读")
    Notification read(@Parameter(hidden = true) AuthService.Actor actor,
                      @PathVariable("id") long id) {
        return notifications.markRead(actor, id);
    }

    @PostMapping("/read-all")
    @Operation(summary = "我的通知全部标记已读")
    Map<String, Integer> readAll(@Parameter(hidden = true) AuthService.Actor actor) {
        return notifications.markAllRead(actor);
    }
}