package com.example.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * 把当前登录身份自动注入控制器方法参数（类型为 AuthService.Actor）。
 *
 * <p>支持两种请求头：{@code Authorization: Bearer <token>}（优先），
 * 以及课堂复现凭据 {@code X-Demo-Key}。两者都没有时按未登录处理。</p>
 */
@Component
public class ActorArgumentResolver implements HandlerMethodArgumentResolver {
    private final AuthService auth;
    private final DemoIdentity classroom;

    /** 注入认证服务与课堂凭据解析器 */
    public ActorArgumentResolver(AuthService auth, DemoIdentity classroom) {
        this.auth = auth;
        this.classroom = classroom;
    }

    /** 只处理类型为 AuthService.Actor 的控制器参数 */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return AuthService.Actor.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        // 优先使用登录令牌；令牌无效时会抛出 401
        String token = request == null ? null : request.getHeader(HttpHeaders.AUTHORIZATION);
        if (token != null && !token.isBlank()) {
            return auth.resolve(token);
        }
        // 令牌缺省时回退到课堂凭据（可在配置中关闭）
        String key = request == null ? null : request.getHeader("X-Demo-Key");
        if (key != null && !key.isBlank()) {
            return classroom.resolve(key);
        }
        // 未携带任何凭据，交给 AuthService 统一决定是否允许匿名访问
        return auth.resolve(null);
    }
}
