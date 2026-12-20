package com.socialpublisher.cloud.impl.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HttpClientConfigTest {
    private final HttpClientConfig config = new HttpClientConfig();
    private CloseableHttpClient client;
    private ServerSocket server;

    @AfterEach
    void close() throws IOException {
        if (client != null) {
            client.close();
        }
        if (server != null) {
            server.close();
        }
    }

    private static HttpProperties http(Integer total, Integer perRoute, Integer validateMs) {
        return new HttpProperties(total, perRoute, 120, validateMs, 7, 45, 300);
    }

    private static UploadProperties uploads(int transferSeconds) {
        return new UploadProperties(null, null, null, null, null, transferSeconds, null, null);
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private PoolingHttpClientConnectionManager poolOf(CloseableHttpClient c) throws Exception {
        return (PoolingHttpClientConnectionManager) field(c, "connManager");
    }

    @Test
    void poolSizesAreTheConfiguredOnes() throws Exception {
        client = config.platformHttpClient(http(150, 40, 2000), uploads(1200));
        PoolingHttpClientConnectionManager pool = poolOf(client);
        assertThat(pool.getMaxTotal()).isEqualTo(150);
        assertThat(pool.getDefaultMaxPerRoute()).isEqualTo(40);
    }

    @Test
    void poolSizesDefaultToTwoHundredAndOneHundred() throws Exception {
        client = config.platformHttpClient(new HttpProperties(null, null, null, null, null, null, null),
                uploads(1200));
        PoolingHttpClientConnectionManager pool = poolOf(client);
        assertThat(pool.getMaxTotal()).isEqualTo(200);
        assertThat(pool.getDefaultMaxPerRoute()).isEqualTo(100);
    }

    @Test
    void timeoutsAreTheConfiguredOnes() throws Exception {
        client = config.platformHttpClient(http(10, 5, 2000), uploads(900));
        @SuppressWarnings("unchecked")
        var resolver = (org.apache.hc.core5.function.Resolver<org.apache.hc.client5.http.HttpRoute, ConnectionConfig>)
                field(poolOf(client), "connectionConfigResolver");
        ConnectionConfig connection = resolver.resolve(null);
        assertThat(connection.getConnectTimeout()).isEqualTo(Timeout.ofSeconds(7));
        assertThat(connection.getSocketTimeout()).isEqualTo(Timeout.ofSeconds(900));
        assertThat(connection.getTimeToLive()).isEqualTo(TimeValue.ofSeconds(120));
        assertThat(connection.getValidateAfterInactivity()).isEqualTo(TimeValue.ofMilliseconds(2000));
        RequestConfig request = (RequestConfig) field(client, "defaultConfig");
        assertThat(request.getResponseTimeout()).isEqualTo(Timeout.ofSeconds(45));
        assertThat(request.getConnectionRequestTimeout()).isEqualTo(Timeout.ofSeconds(30));
    }

    @Test
    void automaticRetriesAreOffSoARequestIsSentOnlyOnce() throws Exception {
        server = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
        AtomicInteger requests = new AtomicInteger();
        Thread acceptor = Thread.startVirtualThread(() -> {
            try {
                while (!server.isClosed()) {
                    try (Socket socket = server.accept()) {
                        readHeaders(socket.getInputStream());
                        requests.incrementAndGet();
                        // close without answering: a client that retries by itself would send it again
                    }
                }
            } catch (IOException ignored) {
                // server closed
            }
        });
        client = config.platformHttpClient(http(10, 5, 2000), uploads(30));

        assertThatThrownBy(() -> client.execute(new HttpGet("http://127.0.0.1:" + server.getLocalPort() + "/post"),
                response -> EntityUtils.toString(response.getEntity()))).isInstanceOf(IOException.class);
        Thread.sleep(500);

        assertThat(requests.get()).isEqualTo(1);
        acceptor.interrupt();
    }

    @Test
    void aConnectionTheServerClosedWhileIdleIsReplacedBeforeUse() throws Exception {
        server = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
        AtomicInteger connections = new AtomicInteger();
        Thread acceptor = Thread.startVirtualThread(() -> {
            try {
                while (!server.isClosed()) {
                    Socket socket = server.accept();
                    connections.incrementAndGet();
                    Thread.startVirtualThread(() -> answerOnceThenClose(socket));
                }
            } catch (IOException ignored) {
                // server closed
            }
        });
        // Check a connection that was idle more than 1 ms before reusing it.
        client = config.platformHttpClient(http(10, 5, 1), uploads(30));
        String url = "http://127.0.0.1:" + server.getLocalPort() + "/ping";

        String first = client.execute(new HttpGet(url), r -> EntityUtils.toString(r.getEntity()));
        Thread.sleep(400); // the server has closed its end by now
        String second = client.execute(new HttpGet(url), r -> EntityUtils.toString(r.getEntity()));
        assertThat(first).isEqualTo("ok");
        assertThat(second).isEqualTo("ok");

        assertThat(connections.get()).isEqualTo(2);
        acceptor.interrupt();
    }

    private static void answerOnceThenClose(Socket socket) {
        try (socket) {
            readHeaders(socket.getInputStream());
            OutputStream out = socket.getOutputStream();
            out.write(("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: keep-alive\r\n\r\nok")
                    .getBytes(StandardCharsets.US_ASCII));
            out.flush();
            Thread.sleep(150);
        } catch (IOException | InterruptedException ignored) {
            // the client went away
        }
    }

    private static void readHeaders(InputStream in) throws IOException {
        int matched = 0;
        int b;
        while (matched < 4 && (b = in.read()) != -1) {
            matched = (b == '\r' && (matched == 0 || matched == 2)) || (b == '\n' && (matched == 1 || matched == 3))
                    ? matched + 1 : (b == '\r' ? 1 : 0);
        }
    }
}
