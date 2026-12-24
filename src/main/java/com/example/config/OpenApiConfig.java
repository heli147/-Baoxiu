package com.example.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger 文档配置。
 *
 * <p>声明接口文档的标题与版本，并注册两种鉴权方式，便于在 Swagger UI 中调试：</p>
 * <ul>
 *   <li>{@code token}：先调用登录接口拿到 token，再以 {@code Authorization: Bearer <token>} 访问受保护接口；</li>
 *   <li>{@code classroom}：课堂实验兼容用的 {@code X-Demo-Key} 请求头。</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(title = "宿舍报修与工单调度", version = "2.0"))
@SecurityScheme(
    name = "token",
    type = SecuritySchemeType.APIKEY,
    in = SecuritySchemeIn.HEADER,
    paramName = "Authorization",
    description = "先在 /api/auth/login 获取 token，再在 Authorize 里输入：Bearer <token>"
)
@SecurityScheme(
    name = "classroom",
    type = SecuritySchemeType.APIKEY,
    in = SecuritySchemeIn.HEADER,
    paramName = "X-Demo-Key",
    description = "课堂复现凭据（实验一/实验二兼容）：student-101 / student-102 / worker-201 / worker-202"
)
public class OpenApiConfig {
}
