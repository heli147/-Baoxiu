package com.example.dto;

import java.util.List;

/**
 * 个人中心更新资料后的响应。
 */
public record ProfileResponse(long userId, String username, String role, String displayName,
                              List<String> skills, String skillNote) {}
