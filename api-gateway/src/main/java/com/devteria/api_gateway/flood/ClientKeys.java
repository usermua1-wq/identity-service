package com.devteria.api_gateway.flood;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.HexFormat;

/** What counts as one client when limiting: an IPv4 address, or an IPv6 /64 network. */
public final class ClientKeys {
    private ClientKeys() {
    }

    /** One IPv6 subscriber gets a whole /64, so limiting single addresses could be dodged by changing address. */
    public static String of(InetAddress ip) {
        return ip instanceof Inet6Address
                ? HexFormat.of().formatHex(ip.getAddress(), 0, 8) + "/64"
                : ip.getHostAddress();
    }
}
