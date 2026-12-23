package com.example.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

// 把当前登录身份自动注入控制器方法参数（类型为 AuthService.Actor）。
// 支持两种请求头：Authorization: Bearer <token>（优先），以及课堂凭据 X-Demo-Key。
@Component
public class ActorArgumentResolver implements HandlerMethodArgumentResolver {
    private final AuthService auth;
    private final DemoIdentity classroom;

    public ActorArgumentResolver(AuthService auth, DemoIdentity classroom) {
        this.auth = auth;
        this.classroom = classroom;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return AuthService.Actor.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        String token = request == null ? null : request.getHeader(HttpHeaders.AUTHORIZATION);
        if (token != null && !token.isBlank()) {
            return auth.resolve(token);
        }
        String key = request == null ? null : request.getHeader("X-Demo-Key");
        if (key != null && !key.isBlank()) {
            return classroom.resolve(key);
        }
        return auth.resolve(null);
    }
}