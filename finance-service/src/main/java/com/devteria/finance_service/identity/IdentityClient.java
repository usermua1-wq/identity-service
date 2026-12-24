package com.devteria.finance_service.identity;

import com.devteria.finance_service.configuration.AppProperties;
import com.devteria.finance_service.dto.response.ApiResponse;
import com.devteria.finance_service.exception.AppException;
import com.devteria.finance_service.exception.ErrorCode;
import com.devteria.finance_service.security.CurrentUser;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Calls to the identity service, which owns accounts, students, classes, sessions, settings, notifications and the
 * audit log. When it doesn't answer: IDENTITY_UNAVAILABLE. Never call it while holding a database lock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdentityClient {
    private final RestClient restClient;
    private final AppProperties properties;

    /** Who this token belongs to; 401 when it is no longer good or the account is locked. */
    public IdentityData.Me me(String authorization) {
        return asUser(() -> restClient.get().uri(properties.identityUri() + "/me")
                .header(HttpHeaders.AUTHORIZATION, authorization).header("X-Query-Log", "off")
                .retrieve().body(new ParameterizedTypeReference<ApiResponse<IdentityData.Me>>() {
                }));
    }

    /** The children linked to this FAMILY account: the identity service decides, from their own token. */
    public List<IdentityData.Student> childrenOf(CurrentUser family) {
        return asUser(() -> restClient.get().uri(properties.identityUri() + "/family/students")
                .header(HttpHeaders.AUTHORIZATION, family.authorization()).header("X-Query-Log", "off")
                .retrieve().body(new ParameterizedTypeReference<ApiResponse<List<IdentityData.Student>>>() {
                }));
    }

    public IdentityData.Directory directory() {
        DirectoryAnswer d = asService(() -> restClient.get().uri(billing("directory")).headers(this::serviceHeaders)
                .retrieve().body(new ParameterizedTypeReference<ApiResponse<DirectoryAnswer>>() {
                }));
        return new IdentityData.Directory(d.students(), d.classes(), d.admins());
    }

    public IdentityData.Settings settings() {
        return asService(() -> restClient.get().uri(billing("settings")).headers(this::serviceHeaders)
                .retrieve().body(new ParameterizedTypeReference<ApiResponse<IdentityData.Settings>>() {
                }));
    }

    /** Also makes the month's sessions that don't exist yet, so that all of them are counted. */
    public IdentityData.BillingMonth prepareMonth(YearMonth month) {
        return asService(() -> restClient.post().uri(billing("months/" + month + "/prepare")).headers(this::serviceHeaders)
                .retrieve().body(new ParameterizedTypeReference<ApiResponse<IdentityData.BillingMonth>>() {
                }));
    }

    /** Delivers events; an event it already has is ignored there. Throws RestClientException when that fails. */
    public void send(List<IdentityData.Event> events) {
        restClient.post().uri(billing("events")).headers(this::serviceHeaders)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("events", events)).retrieve().toBodilessEntity();
    }

    record DirectoryAnswer(@JsonProperty(required = true) List<IdentityData.Student> students,
                           @JsonProperty(required = true) List<IdentityData.Named> classes,
                           @JsonProperty(required = true) List<IdentityData.Named> admins) {
    }

    private String billing(String path) {
        return properties.identityUri() + "/internal/billing/" + path;
    }

    /** These calls serve an action that is in the query log already as this service's own. */
    private void serviceHeaders(HttpHeaders headers) {
        headers.set("X-Service-Key", properties.serviceKey());
        headers.set("X-Query-Log", "off");
    }

    private static <T> T asUser(Supplier<ApiResponse<T>> call) {
        try {
            return result(call.get());
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 401) {
                throw new AppException(e.getResponseBodyAsString().contains("\"code\":" + ErrorCode.ACCOUNT_LOCKED.getCode())
                        ? ErrorCode.ACCOUNT_LOCKED : ErrorCode.UNAUTHENTICATED);
            }
            if (status == 403) {
                throw new AppException(ErrorCode.UNAUTHORIZED);
            }
            throw unavailable(e);
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private static <T> T asService(Supplier<ApiResponse<T>> call) {
        try {
            return result(call.get());
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private static <T> T result(ApiResponse<T> body) {
        if (body == null || body.getResult() == null) {
            throw new AppException(ErrorCode.IDENTITY_UNAVAILABLE);
        }
        return body.getResult();
    }

    private static AppException unavailable(RestClientException e) {
        log.warn("The identity service failed: {}", e.getMessage());
        return new AppException(ErrorCode.IDENTITY_UNAVAILABLE);
    }
}
