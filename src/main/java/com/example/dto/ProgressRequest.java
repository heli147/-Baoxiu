package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 开工、完工接口的请求体：必须填写处理说明，长度不超过 200 个字符。
 *
 * @param note 处理说明，会写入工单历史事件
 */
public record ProgressRequest(
        @NotBlank(message = "处理说明不能为空")
        @Size(max = 200, message = "处理说明长度不能超过 200 个字符")
        @Schema(example = "到场检查，定位漏点")
        String note) {
}
