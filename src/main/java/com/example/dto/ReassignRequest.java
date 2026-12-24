package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 管理员改派工单负责人的请求体。
 *
 * @param workerId 新负责维修员的用户 id
 */
public record ReassignRequest(@NotNull @Schema(example = "3") Long workerId) {
}
