package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordRequest(
        @NotBlank @Schema(example = "123456") String oldPassword,
        @NotBlank @Size(min = 6, max = 64) @Schema(example = "654321") String newPassword) {}