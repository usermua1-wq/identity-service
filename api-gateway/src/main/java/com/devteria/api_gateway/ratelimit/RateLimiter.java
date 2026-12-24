package com.devteria.api_gateway.ratelimit;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import com.devteria.api_gateway.config.AppGatewayProperties;
import com.devteria.api_gateway.config.AppGatewayProperties.Rule;

/**
 * In-memory token buckets, one per rule and client IP. Each bucket holds up to {@code capacity} tokens and refills
 * {@code capacity} tokens per {@code period}, evenly. Counters live in this gateway instance only; running several
 * instances would need a shared store (for example Redis) instead.
 */
@Component
public class RateLimiter {
    private static final String OVERFLOW = "(overflow)";

    /** The answer for one request: allowed, or how many seconds until the next token. */
    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    private record CompiledRule(Rule rule, List<PathPattern> patterns) {
    }

    private final AppGatewayProperties.RateLimit settings;
    private final List<CompiledRule> rules;
    private final Clock clock;
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(AppGatewayProperties properties, Clock clock) {
        this.settings = properties.rateLimit();
        this.clock = clock;
        PathPatternParser parser = PathPatternParser.defaultInstance;
        this.rules = settings.rules().stream()
                .map(r -> new CompiledRule(r, r.paths().stream().map(parser::parse).toList()))
                .toList();
    }

    public boolean enabled() {
        return settings.enabled();
    }

    /** The first rule whose paths match, or null when no rule applies. */
    public Rule ruleFor(org.springframework.http.server.PathContainer path) {
        for (CompiledRule compiled : rules) {
            if (compiled.patterns().stream().anyMatch(p -> p.matches(path))) {
                return compiled.rule();
            }
        }
        return null;
    }

    public Decision tryAcquire(Rule rule, String clientIp) {
        String key = rule.name() + "|" + clientIp;
        if (buckets.size() >= settings.maxClients() && !buckets.containsKey(key)) {
            // A flood from very many IPs must not fill the memory: clients not seen before share one bucket.
            key = rule.name() + "|" + OVERFLOW;
        }
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(rule.capacity(), clock.millis()));
        return bucket.tryTake(rule, clock.millis());
    }

    /** Drops counters of clients that have been quiet for a while, so memory stays small. */
    @Scheduled(fixedDelayString = "PT1M")
    public void cleanUp() {
        long cutoff = clock.millis() - settings.cleanupAfter().toMillis();
        buckets.values().removeIf(b -> b.lastSeen() < cutoff);
    }

    int size() {
        return buckets.size();
    }

    private static final class Bucket {
        private double tokens;
        private long lastRefill;

        Bucket(int capacity, long now) {
            this.tokens = capacity;
            this.lastRefill = now;
        }

        synchronized long lastSeen() {
            return lastRefill;
        }

        synchronized Decision tryTake(Rule rule, long now) {
            double perMilli = (double) rule.capacity() / Math.max(1, rule.period().toMillis());
            if (now > lastRefill) {
                tokens = Math.min(rule.capacity(), tokens + (now - lastRefill) * perMilli);
                lastRefill = now;
            }
            if (tokens >= 1) {
                tokens -= 1;
                return new Decision(true, 0);
            }
            long waitMillis = (long) Math.ceil((1 - tokens) / perMilli);
            return new Decision(false, Math.max(1, (waitMillis + 999) / 1000));
        }
    }
}
