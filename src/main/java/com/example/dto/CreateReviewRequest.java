package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record CreateReviewRequest(
        @Min(1) @Max(5) @Schema(example = "5") int rating,
        @Size(max = 500) @Schema(example = "师傅很专业，下水道通了") String comment) {}