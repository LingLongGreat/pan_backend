package com.pan.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${pan.storage.local-path:./uploads}")
    private String localPath;

    @Value("${pan.storage.resource-url:/uploads/**}")
    private String resourceUrlPattern;

    private final RateLimitInterceptor rateLimitInterceptor;

    public WebConfig(RateLimitInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 文件访问路径映射（头像、上传文件等）
        registry.addResourceHandler(resourceUrlPattern)
                .addResourceLocations("file:" + localPath + "/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册限流拦截器，对所有API进行频率限制
        // 排除部分接口：刷新Token（避免影响用户体验）、文件预览（频繁访问）
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                    "/api/auth/refresh",      // 刷新Token不限流（避免影响用户体验）
                    "/api/file/preview/**"    // 文件预览不限流（频繁访问）
                );
    }
}
