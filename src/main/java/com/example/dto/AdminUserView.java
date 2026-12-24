package com.example.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理员视角的账号信息（不包含密码哈希）。
 *
 * @param skills 维修员擅长类别列表，非维修员为空列表
 * @param skillNote 维修员擅长补充说明
 */
public record AdminUserView(long id, String username, String role, String displayName,
                            boolean enabled, LocalDateTime createdAt,
                            List<String> skills, String skillNote) {}
