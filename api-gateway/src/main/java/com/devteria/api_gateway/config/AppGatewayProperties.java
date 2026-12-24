package com.devteria.api_gateway.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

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
 * @param flood          limits on connections, simultaneous requests and body size
 */
@ConfigurationProperties(prefix = "app.gateway")
public record AppGatewayProperties(
        List<String> publicPaths,
        String verifyUri,
        Duration verifyTimeout,
        int trustedProxies,
        RateLimit rateLimit,
        List<String> blockedPaths,
        List<String> unloggedPaths,
        Flood flood) {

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
        rateLimit = rateLimit == null ? new RateLimit(false, null, 0, null) : rateLimit;
        blockedPaths = blockedPaths == null ? List.of() : List.copyOf(blockedPaths);
        unloggedPaths = unloggedPaths == null ? List.of() : List.copyOf(unloggedPaths);
        flood = flood == null ? new Flood(false, 0, 0, 0, 0, 0, null, null, null) : flood;
    }

    /**
     * @param enabled      turn limiting on or off
     * @param cleanupAfter forget a client's counter after it has been idle this long
     * @param maxClients   counters kept at most; beyond it, new clients share one counter per rule
     * @param rules        checked in order; the first rule whose paths match a request applies
     */
    public record RateLimit(boolean enabled, Duration cleanupAfter, int maxClients, List<Rule> rules) {
        public RateLimit {
            cleanupAfter = cleanupAfter == null ? Duration.ofMinutes(10) : cleanupAfter;
            maxClients = maxClients <= 0 ? 100_000 : maxClients;
            rules = rules == null ? List.of() : List.copyOf(rules);
        }
    }

    /**
     * Protection against floods that the rate limit doesn't see. A missing or non-positive number means its default.
     *
     * @param maxConnections          open connections in total
     * @param maxConnectionsPerClient open connections per client; not applied behind trusted proxies
     * @param maxInFlight             requests handled at the same time, in total
     * @param maxInFlightPerClient    the same, per client
     * @param maxInFlightPublic       the same, for all public paths together
     * @param maxBodySize             largest request body
     * @param bodyReadTimeout         longest pause between two pieces of a request body
     * @param bodyTotalTimeout        longest time to send a whole request body
     */
    public record Flood(boolean enabled, int maxConnections, int maxConnectionsPerClient, int maxInFlight,
            int maxInFlightPerClient, int maxInFlightPublic, DataSize maxBodySize, Duration bodyReadTimeout,
            Duration bodyTotalTimeout) {
        public Flood {
            maxConnections = maxConnections <= 0 ? 2000 : maxConnections;
            maxConnectionsPerClient = maxConnectionsPerClient <= 0 ? 200 : maxConnectionsPerClient;
            maxInFlight = maxInFlight <= 0 ? 150 : maxInFlight;
            maxInFlightPerClient = maxInFlightPerClient <= 0 ? 50 : maxInFlightPerClient;
            maxInFlightPublic = maxInFlightPublic <= 0 ? 40 : maxInFlightPublic;
            maxBodySize = maxBodySize == null ? DataSize.ofMegabytes(1) : maxBodySize;
            bodyReadTimeout = bodyReadTimeout == null ? Duration.ofSeconds(10) : bodyReadTimeout;
            bodyTotalTimeout = bodyTotalTimeout == null ? Duration.ofSeconds(30) : bodyTotalTimeout;
        }
    }

    /** At most {@code capacity} requests per {@code period} per client IP, refilled evenly (token bucket). */
    public record Rule(String name, List<String> paths, int capacity, Duration period) {
        public Rule {
            paths = paths == null ? List.of() : List.copyOf(paths);
        }
    }
}
