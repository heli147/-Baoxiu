package com.example.dto;

import com.example.entity.WorkOrder;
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
        @Size(max = 4) @Schema(description = "维修员擅长类别（多选，仅 WORKER 可填）") List<WorkOrder.Category> skills,
        @Size(max = 100) @Schema(description = "擅长补充说明（选填，仅 WORKER 可填）", example = "开锁、疏通、换纱窗") String skillNote) {}