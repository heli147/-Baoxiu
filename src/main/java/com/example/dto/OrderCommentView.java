package com.example.dto;

import java.time.LocalDateTime;

/**
 * 工单留言视图：附带作者展示名与角色，前端据角色区分气泡颜色。
 *
 * @param authorRole 作者角色（STUDENT / WORKER / ADMIN）
 */
public record OrderCommentView(long id, long authorId, String authorName, String authorRole,
                               String content, LocalDateTime createdAt) {}
