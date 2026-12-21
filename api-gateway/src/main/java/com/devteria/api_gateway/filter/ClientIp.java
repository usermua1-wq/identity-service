package com.devteria.api_gateway.filter;

import java.net.InetSocketAddress;

import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.web.server.ServerWebExchange;

final class ClientIp {
    private ClientIp() {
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
