package com.devteria.api_gateway.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Gateway settings under {@code app.gateway}. Paths are the paths clients call, before the route strips its prefix
 * (for example {@code /api/v1/identity/auth/login}).
 *
 * @param publicPaths    requests that need no token (login, refresh...); patterns as in {@code PathPattern}
 * @param verifyUri      endpoint of the identity service that says whether a token is valid
 * @param verifyTimeout  how long to wait for that answer
 * @param trustedProxies number of reverse proxies in front of the gateway whose X-Forwarded-For can be trusted;
 *                       0 means clients connect directly, so their forwarded headers are dropped
 * @param rateLimit      per-client request limits
 * @param blockedPaths   never routed, answered 404 (code 2004) as if they did not exist: service-to-service
 *                       endpoints such as the log service's ingest (any service's internal/ paths)
 * @param unloggedPaths  requests whose token check is kept out of the query log (the query-log screen itself)
 */
@ConfigurationProperties(prefix = "app.gateway")
public record AppGatewayProperties(
        List<String> publicPaths,
        String verifyUri,
        Duration verifyTimeout,
        int trustedProxies,
        RateLimit rateLimit,
        List<String> blockedPaths,
        List<String> unloggedPaths) {

    public AppGatewayProperties {
        if (verifyUri == null || verifyUri.isBlank()) {
            // Happens when the gateway runs on another project's classpath (e.g. an IntelliJ run config using the
            // identity-service module): api-gateway's own application.yaml isn't loaded, the identity service's is,
            // and the gateway would quietly start on 8080. Stop before the server binds a port.
            throw new IllegalStateException("app.gateway.verify-uri is not set: api-gateway's application.yaml was "
                    + "not loaded. Run the gateway with the api-gateway module's classpath (cd api-gateway && "
                    + "./mvnw spring-boot:run, or in IntelliJ add api-gateway/pom.xml as a Maven project and set the "
                    + "run configuration's module to api-gateway).");
        }
        publicPaths = publicPaths == null ? List.of() : List.copyOf(publicPaths);
        verifyTimeout = verifyTimeout == null ? Duration.ofSeconds(5) : verifyTimeout;
        rateLimit = rateLimit == null ? new RateLimit(false, null, null) : rateLimit;
        blockedPaths = blockedPaths == null ? List.of() : List.copyOf(blockedPaths);
        unloggedPaths = unloggedPaths == null ? List.of() : List.copyOf(unloggedPaths);
    }

    /**
     * @param enabled      turn limiting on or off
     * @param cleanupAfter forget a client's counter after it has been idle this long
     * @param rules        checked in order; the first rule whose paths match a request applies
     */
    public record RateLimit(boolean enabled, Duration cleanupAfter, List<Rule> rules) {
        public RateLimit {
            cleanupAfter = cleanupAfter == null ? Duration.ofMinutes(10) : cleanupAfter;
            rules = rules == null ? List.of() : List.copyOf(rules);
        }
    }

    /** At most {@code capacity} requests per {@code period} per client IP, refilled evenly (token bucket). */
    public record Rule(String name, List<String> paths, int capacity, Duration period) {
        public Rule {
            paths = paths == null ? List.of() : List.copyOf(paths);
        }
    }
}
