package com.devteria.finance_service.configuration;

import com.devteria.finance_service.security.AccessInterceptor;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

@Configuration
public class AppConfig {
    /** Business time: never Instant.now(), so tests can move time. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** For calls to the identity service. */
    @Bean
    RestClient restClient(RestClient.Builder builder, AppProperties properties) {
        var settings = ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        return builder.requestFactory(ClientHttpRequestFactories.get(settings)).build();
    }

    /** Every path goes through the access check; only the health check is open. */
    @Bean
    WebMvcConfigurer access(AccessInterceptor interceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor).addPathPatterns("/**").excludePathPatterns("/error")
                        .order(Ordered.HIGHEST_PRECEDENCE);
            }
        };
    }
}
