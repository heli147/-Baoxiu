package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 学生评价已完成工单的请求体。
 *
 * @param rating 评分，1~5 分
 * @param comment 评价文字（选填，不超过 500 字）
 */
public record CreateReviewRequest(
        @Min(1) @Max(5) @Schema(example = "5") int rating,
        @Size(max = 500) @Schema(example = "师傅很专业，下水道通了") String comment) {}
