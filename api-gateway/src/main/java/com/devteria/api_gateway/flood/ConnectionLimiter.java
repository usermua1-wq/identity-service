package com.devteria.api_gateway.flood;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.web.embedded.netty.NettyReactiveWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.stereotype.Component;

import com.devteria.api_gateway.config.AppGatewayProperties;

import io.netty.channel.Channel;

/**
 * Limits at the connection level, before any request exists: open connections in total and per client IP, and how
 * long a client may take to send a request body. Together with {@code server.netty.idle-timeout} (time to send the
 * headers) this stops clients that hold connections open by sending very slowly (Slowloris). Connections over a
 * limit are closed without an answer.
 */
@Component
public class ConnectionLimiter implements WebServerFactoryCustomizer<NettyReactiveWebServerFactory> {
    private final AppGatewayProperties.Flood settings;
    private final boolean perClient;
    private final AtomicInteger total = new AtomicInteger();
    private final ConcurrentMap<String, Integer> byClient = new ConcurrentHashMap<>();

    public ConnectionLimiter(AppGatewayProperties properties) {
        this.settings = properties.flood();
        // Behind a reverse proxy every connection comes from the proxy; it has to limit connections per client.
        this.perClient = properties.trustedProxies() == 0;
    }

    @Override
    public void customize(NettyReactiveWebServerFactory factory) {
        if (!settings.enabled()) {
            return;
        }
        factory.addServerCustomizers(server -> server
                .readTimeout(settings.bodyReadTimeout())
                .requestTimeout(settings.bodyTotalTimeout())
                .doOnChannelInit((observer, channel, address) -> register(channel)));
    }

    private void register(Channel channel) {
        String client = perClient ? clientOf(channel.remoteAddress()) : null;
        if (total.incrementAndGet() > settings.maxConnections()) {
            total.decrementAndGet();
            channel.close();
            return;
        }
        if (client != null && byClient.merge(client, 1, Integer::sum) > settings.maxConnectionsPerClient()) {
            release(client);
            channel.close();
            return;
        }
        channel.closeFuture().addListener(closed -> release(client));
    }

    private void release(String client) {
        total.decrementAndGet();
        if (client != null) {
            byClient.computeIfPresent(client, (k, n) -> n > 1 ? n - 1 : null);
        }
    }

    private static String clientOf(SocketAddress address) {
        InetAddress ip = address instanceof InetSocketAddress inet ? inet.getAddress() : null;
        return ip == null ? null : ClientKeys.of(ip);
    }
}
