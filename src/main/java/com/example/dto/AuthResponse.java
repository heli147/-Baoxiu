package com.example.dto;

import java.util.List;

/**
 * 登录 / 注册成功后的响应：令牌与当前用户展示信息。
 *
 * @param token 会话令牌，后续请求放在 Authorization: Bearer <token> 中
 */
public record AuthResponse(String token, long userId, String username, String role,
                           String displayName, List<String> skills, String skillNote) {}
