package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求体。
 *
 * @param username 用户名
 * @param password 明文密码，由服务层与数据库中的 BCrypt 哈希比对
 */
public record LoginRequest(
        @NotBlank @Schema(example = "xiaoming") String username,
        @NotBlank @Schema(example = "123456") String password) {}
