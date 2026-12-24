package com.example.config;

import com.example.security.ActorArgumentResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：控制器 Actor 参数注入 + 报修照片静态映射。
 *
 * <p>控制器方法里的 {@code AuthService.Actor} 参数由 {@link ActorArgumentResolver}
 * 从请求头中解析登录身份后自动注入；{@code /uploads/**} 请求则直接映射到本地
 * 上传目录（UUID 文件名本身充当访问凭据）。</p>
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {
    private final ActorArgumentResolver actorArgumentResolver;
    /** 上传目录的 file: URI，末尾带斜杠，供 Spring 资源映射使用 */
    private final String uploadLocation;

    /**
     * 构造 Web 配置并准备上传目录。
     *
     * @param actorArgumentResolver 登录身份参数解析器
     * @param uploadDir 上传目录，可通过 app.upload-dir 配置，默认 uploads
     * @throws IOException 创建上传目录失败时抛出
     */
    public WebConfig(ActorArgumentResolver actorArgumentResolver,
                     @Value("${app.upload-dir:uploads}") String uploadDir) throws IOException {
        this.actorArgumentResolver = actorArgumentResolver;
        var dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        this.uploadLocation = dir.toUri().toString();
        // 启动时打印实际生效的上传目录，便于排查图片无法访问的问题
        System.out.println("[upload-dir] " + dir);
    }

    /**
     * 注册 Actor 参数解析器，使控制器可以直接声明 {@code AuthService.Actor} 入参。
     */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(actorArgumentResolver);
    }

    /**
     * 把 /uploads/** 映射到本地上传目录，前端即可通过 URL 直接访问工单照片。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**").addResourceLocations(uploadLocation);
    }
}
