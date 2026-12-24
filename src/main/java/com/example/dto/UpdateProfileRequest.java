package com.example.dto;

import com.example.entity.WorkOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 个人中心修改资料的请求体。
 *
 * @param displayName 新的显示名（必填）
 * @param skills 维修员擅长类别（仅 WORKER 生效）
 * @param skillNote 维修员擅长补充说明（仅 WORKER 生效）
 */
public record UpdateProfileRequest(
        @NotBlank @Size(max = 50) @Schema(example = "李师傅") String displayName,
        @Size(max = 4) List<WorkOrder.Category> skills,
        @Size(max = 100) String skillNote) {}
