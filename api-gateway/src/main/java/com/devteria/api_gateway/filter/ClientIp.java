package com.devteria.api_gateway.filter;

import java.net.InetSocketAddress;

import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.web.server.ServerWebExchange;

import com.devteria.api_gateway.flood.ClientKeys;

final class ClientIp {
    private ClientIp() {
    }

    /** The client as limits count it: see {@link ClientKeys}. */
    static String key(ServerWebExchange exchange, RemoteAddressResolver resolver) {
        InetSocketAddress address = resolver.resolve(exchange);
        return address != null && address.getAddress() != null
                ? ClientKeys.of(address.getAddress())
                : of(exchange, resolver);
    }

    /** The client's IP as the resolver sees it, or "unknown". */
    static String of(ServerWebExchange exchange, RemoteAddressResolver resolver) {
        InetSocketAddress address = resolver.resolve(exchange);
        if (address == null) {
            return "unknown";
        }
        return address.getAddress() != null ? address.getAddress().getHostAddress() : address.getHostString();
    }
}
