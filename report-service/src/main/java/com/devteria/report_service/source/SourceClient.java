package com.devteria.report_service.source;

import java.net.URI;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import com.devteria.report_service.config.AppProperties;
import com.devteria.report_service.dto.ApiResponse;
import com.devteria.report_service.dto.DebtReportDTO;
import com.devteria.report_service.dto.RevenueReportDTO;
import com.devteria.report_service.error.AppException;
import com.devteria.report_service.error.ErrorCode;
import com.devteria.report_service.security.AdminOnlyInterceptor;

/** Reads the other services' /internal/** endpoints with the shared key. Any failure is SOURCE_UNAVAILABLE. */
@Component
public class SourceClient {
    private static final Logger log = LoggerFactory.getLogger(SourceClient.class);
    private static final String REQUEST_ID = "X-Request-Id";

    private final RestClient restClient;
    private final AppProperties properties;

    public SourceClient(RestClient restClient, AppProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public List<SourceData.AttendanceRow> attendance(LocalDate from, LocalDate to, String classId) {
        return get(reports("attendance").queryParam("from", from).queryParam("to", to), "classId", classId,
                new ParameterizedTypeReference<>() {
                });
    }

    public List<SourceData.ClassRow> classes() {
        return get(reports("classes"), null, null, new ParameterizedTypeReference<>() {
        });
    }

    public List<SourceData.EnrollmentRow> enrollments() {
        return get(reports("enrollments"), null, null, new ParameterizedTypeReference<>() {
        });
    }

    public List<SourceData.TeacherRow> teaching(YearMonth month) {
        return get(reports("teaching").queryParam("month", month), null, null, new ParameterizedTypeReference<>() {
        });
    }

    public RevenueReportDTO revenue(YearMonth month) {
        return get(finance("revenue").queryParam("month", month), null, null, new ParameterizedTypeReference<>() {
        });
    }

    /** month and classId may be null. */
    public DebtReportDTO debts(YearMonth month, String classId) {
        UriComponentsBuilder uri = finance("debts");
        if (month != null) {
            uri.queryParam("period", month);
        }
        return get(uri, "classId", classId, new ParameterizedTypeReference<>() {
        });
    }

    private UriComponentsBuilder reports(String name) {
        return UriComponentsBuilder.fromUriString(properties.identityUri() + "/internal/reports/" + name);
    }

    private UriComponentsBuilder finance(String name) {
        return UriComponentsBuilder.fromUriString(properties.financeUri() + "/" + name);
    }

    /** param/value: an optional filter typed by the client, encoded as one value so it can't add parameters. */
    private <T> T get(UriComponentsBuilder uri, String param, String value,
                      ParameterizedTypeReference<ApiResponse<T>> type) {
        URI target = value == null || value.isBlank() ? uri.encode().build().toUri()
                : uri.queryParam(param, "{value}").encode().buildAndExpand(value.trim()).toUri();
        try {
            ApiResponse<T> body = restClient.get().uri(target)
                    .headers(h -> {
                        h.set("X-Service-Key", properties.serviceKey());
                        // So the query log shows whose action it was, under the same request id.
                        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes current) {
                            Object user = current.getAttribute(AdminOnlyInterceptor.USERNAME, RequestAttributes.SCOPE_REQUEST);
                            if (user != null) h.set("X-On-Behalf-Of", user.toString());
                            String id = current.getRequest().getHeader(REQUEST_ID);
                            if (id != null) h.set(REQUEST_ID, id);
                        }
                    })
                    .retrieve().body(type);
            if (body == null || body.result() == null) {
                throw new AppException(ErrorCode.SOURCE_UNAVAILABLE);
            }
            return body.result();
        } catch (RestClientException e) {
            log.warn("{} failed: {}", target.getPath(), e.getMessage());
            throw new AppException(ErrorCode.SOURCE_UNAVAILABLE);
        }
    }
}
