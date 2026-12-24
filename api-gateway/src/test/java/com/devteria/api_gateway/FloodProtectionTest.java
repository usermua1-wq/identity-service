package com.devteria.api_gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.devteria.api_gateway.config.AppGatewayProperties;
import com.devteria.api_gateway.config.AppGatewayProperties.RateLimit;
import com.devteria.api_gateway.config.AppGatewayProperties.Rule;
import com.devteria.api_gateway.flood.ClientKeys;
import com.devteria.api_gateway.ratelimit.RateLimiter;

/** The flood limits, set very low, against the real server with raw sockets. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FloodProtectionTest {
    private static final StubService STUB;

    static {
        try {
            STUB = new StubService();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("IDENTITY_SERVICE_URL", STUB::url);
        registry.add("LOG_SERVICE_URL", STUB::url); // never a log service running on this machine
        registry.add("server.netty.idle-timeout", () -> "1s");
        registry.add("app.gateway.public-paths[0]", () -> "/api/v1/identity/auth/login");
        registry.add("app.gateway.public-paths[1]", () -> "/api/v1/identity/slow");
        registry.add("app.gateway.flood.max-connections-per-client", () -> 8);
        registry.add("app.gateway.flood.max-in-flight-per-client", () -> 3);
        registry.add("app.gateway.flood.max-in-flight-public", () -> 2);
        registry.add("app.gateway.flood.max-body-size", () -> "1KB");
        registry.add("app.gateway.flood.body-read-timeout", () -> "1s");
        registry.add("app.gateway.flood.body-total-timeout", () -> "2s");
    }

    @LocalServerPort
    int port;

    private final List<Socket> sockets = new ArrayList<>();
    private HttpClient http;

    @BeforeEach
    void open() {
        STUB.reset();
        http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    @AfterEach
    void close() throws Exception {
        for (Socket socket : sockets) {
            socket.close();
        }
        http.close();
        Thread.sleep(200); // the gateway sees the closed connections
    }

    @AfterAll
    static void stopStub() {
        STUB.stop();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }

    private HttpRequest me() {
        return request("/api/v1/identity/me").header("Authorization", "Bearer " + StubService.GOOD_TOKEN).build();
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private Socket connect() throws IOException {
        Socket socket = new Socket("127.0.0.1", port);
        sockets.add(socket);
        return socket;
    }

    /** Sends one byte every 200 ms; true when the server closes the connection within {@code limit}. */
    private static boolean closedWhileDribbling(Socket socket, Duration limit) throws Exception {
        socket.setSoTimeout(200);
        long end = System.nanoTime() + limit.toNanos();
        while (System.nanoTime() < end) {
            try {
                socket.getOutputStream().write('a');
                if (socket.getInputStream().read() < 0) {
                    return true;
                }
            } catch (SocketTimeoutException stillOpen) {
                // keep dribbling
            } catch (SocketException closed) {
                return true;
            }
        }
        return false;
    }

    @Test
    void headersSentTooSlowlyCloseTheConnection() throws Exception {
        Socket socket = connect();
        socket.getOutputStream().write("GET /actuator/health HTTP/1.1\r\nHost: x\r\nX-Slow: ".getBytes(StandardCharsets.US_ASCII));
        assertThat(closedWhileDribbling(socket, Duration.ofSeconds(5))).isTrue();
    }

    @Test
    void bodySentTooSlowlyClosesTheConnection() throws Exception {
        Socket socket = connect();
        socket.getOutputStream().write(("POST /api/v1/identity/auth/login HTTP/1.1\r\nHost: x\r\n"
                + "Content-Type: application/json\r\nContent-Length: 1000\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        assertThat(closedWhileDribbling(socket, Duration.ofSeconds(6))).isTrue();
    }

    @Test
    void slowAnswersAreNotCutByTheTimeouts() throws Exception {
        assertThat(send(request("/api/v1/identity/slow").build()).statusCode()).isEqualTo(200);
    }

    @Test
    void oneClientCannotHoldMoreConnectionsThanItsShare() throws Exception {
        for (int i = 0; i < 8; i++) {
            connect();
        }
        Thread.sleep(200);
        Socket extra = connect();
        extra.setSoTimeout(700); // shorter than the idle timeout, so only the limit can close it
        int read;
        try {
            read = extra.getInputStream().read();
        } catch (SocketTimeoutException stillOpen) {
            read = 0;
        } catch (SocketException reset) {
            read = -1;
        }
        assertThat(read).isEqualTo(-1);

        for (Socket socket : sockets) {
            socket.close();
        }
        Thread.sleep(300);
        assertThat(send(me()).statusCode()).as("places are given back").isEqualTo(200);
    }

    @Test
    void publicFloodIsShedWhileLoggedInUsersKeepWorking() throws Exception {
        var slow = request("/api/v1/identity/slow").build();
        List<CompletableFuture<HttpResponse<String>>> busy = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            busy.add(http.sendAsync(slow, HttpResponse.BodyHandlers.ofString()));
        }
        Thread.sleep(700);
        HttpResponse<String> shed = send(slow);
        assertThat(shed.statusCode()).isEqualTo(503);
        assertThat(shed.body()).contains("2005");
        assertThat(shed.headers().firstValue("Retry-After")).isPresent();
        assertThat(send(me()).statusCode()).isEqualTo(200);

        for (var answer : busy) {
            assertThat(answer.get().statusCode()).isEqualTo(200);
        }
        assertThat(send(slow).statusCode()).as("places are given back").isEqualTo(200);
    }

    @Test
    void oneClientCannotHaveTooManyRequestsAtOnce() throws Exception {
        var slow = request("/api/v1/identity/slow").build();
        List<CompletableFuture<HttpResponse<String>>> busy = new ArrayList<>();
        busy.add(http.sendAsync(slow, HttpResponse.BodyHandlers.ofString()));
        busy.add(http.sendAsync(slow, HttpResponse.BodyHandlers.ofString()));
        busy.add(http.sendAsync(request("/api/v1/log/slow")
                .header("Authorization", "Bearer " + StubService.GOOD_TOKEN).build(), HttpResponse.BodyHandlers.ofString()));
        Thread.sleep(700);
        HttpResponse<String> refused = send(me());
        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(refused.body()).contains("2001");
        for (var answer : busy) {
            answer.join();
        }
    }

    @Test
    void largeBodiesAreRefusedWithAndWithoutADeclaredLength() throws Exception {
        byte[] large = new byte[5000];
        var declared = send(request("/api/v1/identity/auth/login")
                .POST(HttpRequest.BodyPublishers.ofByteArray(large)).build());
        assertThat(declared.statusCode()).isEqualTo(413);
        assertThat(declared.body()).contains("2006");

        var chunked = send(request("/api/v1/identity/auth/login")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new java.io.ByteArrayInputStream(large))).build());
        assertThat(chunked.statusCode()).isEqualTo(413);
        assertThat(chunked.body()).contains("2006");
        assertThat(STUB.receivedAt("/identity/auth/login")).isEmpty();

        var small = send(request("/api/v1/identity/auth/login")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new java.io.ByteArrayInputStream(new byte[500]))).build());
        assertThat(small.statusCode()).isEqualTo(200);
    }

    @Test
    void ipv6ClientsAreCountedPerNetwork() throws Exception {
        String first = ClientKeys.of(InetAddress.getByName("2001:db8:1:2::1"));
        assertThat(ClientKeys.of(InetAddress.getByName("2001:db8:1:2:aaaa::9"))).isEqualTo(first);
        assertThat(ClientKeys.of(InetAddress.getByName("2001:db8:1:3::1"))).isNotEqualTo(first);
        assertThat(ClientKeys.of(InetAddress.getByName("10.0.0.7"))).isEqualTo("10.0.0.7");
    }

    @Test
    void countersStopGrowingWhenVeryManyClientsCome() {
        Rule rule = new Rule("default", List.of("/**"), 2, Duration.ofMinutes(1));
        RateLimiter limiter = new RateLimiter(new AppGatewayProperties(null, "http://x", null, 0,
                new RateLimit(true, null, 2, List.of(rule)), null, null, null), Clock.systemUTC());
        assertThat(limiter.tryAcquire(rule, "known-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire(rule, "known-2").allowed()).isTrue();
        assertThat(limiter.tryAcquire(rule, "new-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire(rule, "new-2").allowed()).isTrue();
        assertThat(limiter.tryAcquire(rule, "new-3").allowed()).as("new clients share one counter").isFalse();
        assertThat(limiter.tryAcquire(rule, "known-1").allowed()).as("known clients keep their own").isTrue();
    }
}
