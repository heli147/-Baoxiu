package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 工单留言请求体。
 *
 * @param content 留言内容，必填且不超过 500 字
 */
public record CreateCommentRequest(
        @NotBlank @Size(max = 500) @Schema(example = "师傅您好，钥匙在宿管阿姨那里") String content) {}
