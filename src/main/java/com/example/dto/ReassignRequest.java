package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ReassignRequest(@NotNull @Schema(example = "3") Long workerId) {
}
