package com.example.dto;

import com.example.entity.WorkOrder.Category;
import com.example.security.AuthService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 30) @Schema(example = "xiaoming") String username,
        @NotBlank @Size(min = 6, max = 64) @Schema(example = "123456") String password,
        @NotNull AuthService.Role role,
        @Size(max = 50) @Schema(example = "小明") String displayName,
        @Size(max = 4) @Schema(description = "维修员擅长类别（多选，仅 WORKER 可填）") List<@NotNull Category> skills,
        @Size(max = 310) @Schema(description = "其他维修技能，以顿号分隔（仅 WORKER 可填）", example = "开锁、疏通、换纱窗") String skillNote) {}