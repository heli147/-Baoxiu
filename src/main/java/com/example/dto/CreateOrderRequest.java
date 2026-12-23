package com.example.dto;

import com.example.entity.WorkOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(@NotNull WorkOrder.Category category,
        @NotBlank @Size(max = 80) @Schema(example = "3栋 502") String room,
        @NotBlank @Size(max = 500) @Schema(example = "洗手盆下方漏水") String description) {}
