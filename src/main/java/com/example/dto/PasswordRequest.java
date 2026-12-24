package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密码请求体。
 *
 * @param oldPassword 原密码，用于校验身份
 * @param newPassword 新密码，长度 6~64 位
 */
public record PasswordRequest(
        @NotBlank @Schema(example = "123456") String oldPassword,
        @NotBlank @Size(min = 6, max = 64) @Schema(example = "654321") String newPassword) {}
