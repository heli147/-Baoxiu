package com.example.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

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