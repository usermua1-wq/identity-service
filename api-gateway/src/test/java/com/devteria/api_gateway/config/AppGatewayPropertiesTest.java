package com.devteria.api_gateway.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;

import com.devteria.api_gateway.ApiGatewayApplication;

class AppGatewayPropertiesTest {

    @Test
    void missingVerifyUriMeansTheGatewayConfigWasNotLoaded() {
        assertThatThrownBy(() -> new AppGatewayProperties(null, null, null, 0, null, null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("api-gateway's application.yaml was not loaded");
    }

    @Test
    void gatewayRefusesToStartWithoutItsOwnConfig() {
        // Same as running on another module's classpath: no api-gateway application.yaml is found.
        SpringApplication app = new SpringApplication(ApiGatewayApplication.class);
        app.setWebApplicationType(WebApplicationType.REACTIVE);
        assertThatThrownBy(() -> app.run("--spring.config.name=not-there", "--server.port=0"))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.gateway.verify-uri is not set");
    }
}
