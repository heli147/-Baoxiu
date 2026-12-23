package com.example.dto;

import com.example.security.AuthService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 30) @Schema(example = "xiaoming") String username,
        @NotBlank @Size(min = 6, max = 64) @Schema(example = "123456") String password,
        @NotNull AuthService.Role role,
        @Size(max = 50) @Schema(example = "小明") String displayName) {}