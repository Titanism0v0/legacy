package com.overseas.purchase.config;

import com.overseas.purchase.interceptor.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Web閰嶇疆绫? */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Value("${file.upload.path:./uploads/}")
    private String uploadPath;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/login",
                        "/register",
                        "/legal/current",
                        "/exchange-rate/current",
                        "/category/list",
                        "/product/list",
                        "/product/detail/**",
                        "/order/estimate",
                        "/order/status-flow",
                        "/security-question/list",
                        "/user/reset-password-by-questions",
                        "/payment/notify/wechat",
                        "/payment/notify/alipay",
                        "/actuator/health/**",
                        "/static/**",
                        "/seller-review/list"
                );
    }

    /**
     * 鍥剧墖闈欐€佽祫婧愭槧灏?     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path resolvedUploadPath = Paths.get(uploadPath).toAbsolutePath().normalize();
        registry.addResourceHandler("/upload/avatar/**")
                .addResourceLocations(resolvedUploadPath.resolve("avatar").toUri().toString());
        registry.addResourceHandler("/upload/product/**")
                .addResourceLocations(resolvedUploadPath.resolve("product").toUri().toString());
        registry.addResourceHandler("/upload/community/**")
                .addResourceLocations(resolvedUploadPath.resolve("community").toUri().toString());
    }
}
