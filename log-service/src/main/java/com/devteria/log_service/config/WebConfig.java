package com.devteria.log_service.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.devteria.log_service.security.AdminOnlyInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AdminOnlyInterceptor adminOnlyInterceptor;

    public WebConfig(AdminOnlyInterceptor adminOnlyInterceptor) {
        this.adminOnlyInterceptor = adminOnlyInterceptor;
    }

    /** Everything but the service-to-service ingest (own key) and errors needs an ADMIN. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminOnlyInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/internal/**", "/error");
    }
}
