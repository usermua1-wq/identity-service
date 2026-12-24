package com.devteria.report_service.config;

import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.devteria.report_service.security.AdminOnlyInterceptor;

@Configuration
public class AppConfig {

    @Bean
    RestClient restClient(RestClient.Builder builder, AppProperties properties) {
        var settings = ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        return builder.requestFactory(ClientHttpRequestFactories.get(settings)).build();
    }

    /** Every report is for the Admin (AD-12). */
    @Bean
    WebMvcConfigurer adminOnly(AdminOnlyInterceptor interceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor).addPathPatterns("/**").excludePathPatterns("/error");
            }
        };
    }
}
