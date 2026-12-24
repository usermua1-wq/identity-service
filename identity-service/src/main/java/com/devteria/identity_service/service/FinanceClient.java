package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppFinanceProperties;
import com.devteria.identity_service.configuration.AppInternalProperties;
import com.devteria.identity_service.dto.response.ApiResponse;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.security.ServiceKeyFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/** The one thing asked of finance-service: who still owes fees. */
@Slf4j
@Component
public class FinanceClient {
    private final RestClient restClient;
    private final AppFinanceProperties properties;
    private final AppInternalProperties internal;

    public FinanceClient(RestClient.Builder builder, AppFinanceProperties properties, AppInternalProperties internal) {
        this.restClient = builder.requestFactory(ClientHttpRequestFactories.get(ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(properties.connectTimeout()).withReadTimeout(properties.readTimeout()))).build();
        this.properties = properties;
        this.internal = internal;
    }

    /** AD-11: students who still owe on their newest invoice. FINANCE_UNAVAILABLE when finance-service doesn't answer. */
    public List<String> studentIdsOwing() {
        try {
            ApiResponse<List<String>> body = restClient.get().uri(properties.uri() + "/internal/students-owing")
                    .header(ServiceKeyFilter.KEY_HEADER, internal.key())
                    .retrieve().body(new ParameterizedTypeReference<>() {
                    });
            if (body == null || body.getResult() == null) {
                throw new AppException(ErrorCode.FINANCE_UNAVAILABLE);
            }
            return body.getResult();
        } catch (RestClientException e) {
            log.warn("finance-service failed: {}", e.getMessage());
            throw new AppException(ErrorCode.FINANCE_UNAVAILABLE);
        }
    }
}
