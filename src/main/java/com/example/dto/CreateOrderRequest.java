package com.example.dto;

import com.example.entity.WorkOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 学生提交报修的请求体，字段均会经过 Jakarta Bean Validation 校验。
 *
 * @param category 报修类别（必填）
 * @param priority 紧急程度，为空时由服务层按 NORMAL 处理
 * @param room 报修房间号
 * @param contactPhone 联系电话（选填，只能是数字、+、- 与空格）
 * @param expectTime 期望上门时间（选填）
 * @param description 故障描述
 */
public record CreateOrderRequest(
        @NotNull WorkOrder.Category category,
        @Schema(description = "紧急程度：NORMAL 普通 / URGENT 紧急 / CRITICAL 特急，不传默认 NORMAL")
        WorkOrder.Priority priority,
        @NotBlank @Size(max = 80) @Schema(example = "3栋 502") String room,
        @Size(max = 30) @Pattern(regexp = "^$|^[0-9+\\-\\s]{0,30}$", message = "联系电话格式不正确")
        @Schema(example = "13800138000") String contactPhone,
        @Size(max = 40) @Schema(example = "今天下午 14:00-18:00") String expectTime,
        @NotBlank @Size(max = 500) @Schema(example = "洗手盆下方漏水") String description,
        Long skillId,
        @Size(max = 30) String skillRequest) {}