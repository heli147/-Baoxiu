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

// Web 配置：控制器 Actor 参数注入 + 报修照片静态映射（/uploads/** 直接读本地目录，UUID 文件名即访问凭据）。
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {
    private final ActorArgumentResolver actorArgumentResolver;
    private final String uploadLocation;

    public WebConfig(ActorArgumentResolver actorArgumentResolver,
                     @Value("${app.upload-dir:uploads}") String uploadDir) throws IOException {
        this.actorArgumentResolver = actorArgumentResolver;
        var dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        this.uploadLocation = dir.toUri().toString();
        System.out.println("[upload-dir] " + dir);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(actorArgumentResolver);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**").addResourceLocations(uploadLocation);
    }
}