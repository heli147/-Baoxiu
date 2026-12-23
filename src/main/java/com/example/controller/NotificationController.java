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
    private final AuthService auth;

    public NotificationController(NotificationService notifications, AuthService auth) {
        this.notifications = notifications;
        this.auth = auth;
    }

    @GetMapping
    @Operation(summary = "我的通知列表（id 降序，最多 50 条）")
    List<Notification> list(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        return notifications.list(auth.resolve(token));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "我的未读通知数")
    Map<String, Long> unreadCount(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        return notifications.unreadCount(auth.resolve(token));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "标记单条通知已读")
    Notification read(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                      @PathVariable("id") long id) {
        return notifications.markRead(auth.resolve(token), id);
    }

    @PostMapping("/read-all")
    @Operation(summary = "我的通知全部标记已读")
    Map<String, Integer> readAll(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        return notifications.markAllRead(auth.resolve(token));
    }

}
