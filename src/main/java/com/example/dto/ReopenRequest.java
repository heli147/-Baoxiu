package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 学生申请返修的请求体。
 *
 * @param note 返修原因说明（选填，最多 200 字）
 */
public record ReopenRequest(@Size(max = 200) @Schema(example = "水龙头还是有点渗水，麻烦再检查一下") String note) {}
