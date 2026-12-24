package com.example.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 管理员启用 / 禁用账号的请求体。
 *
 * @param enabled true 启用，false 禁用
 */
public record UserStatusRequest(@NotNull Boolean enabled) {}
