package com.socialpublisher.cloud.impl.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs against a small HTTP server on a free loopback port; nothing outside the test JVM is touched. */
class FileSourceTest {
    private static final byte[] CONTENT = new byte[1000];

    static {
        for (int i = 0; i < CONTENT.length; i++) {
            CONTENT[i] = (byte) (i % 251);
        }
    }

    private HttpServer server;
    private CloseableHttpClient http;
    private FileSource source;
    private String base;
    /** "METHOD path Range-header" of every request the server saw. */
    private final List<String> seen = new CopyOnWriteArrayList<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        // Honours Range; refuses HEAD, like a pre-signed link.
        server.createContext("/file", exchange -> {
            record(exchange);
            if (!exchange.getRequestMethod().equals("GET")) {
                reply(exchange, 403, new byte[0]);
                return;
            }
            serveRange(exchange);
        });
        // Ignores Range and always sends the whole file with Content-Length.
        server.createContext("/norange", exchange -> {
            record(exchange);
            reply(exchange, 200, CONTENT);
        });
        // 200 with no Content-Length (chunked).
        server.createContext("/nosize", exchange -> {
            record(exchange);
            exchange.sendResponseHeaders(200, 0);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(CONTENT);
            }
        });
        // 206 that does not say the total.
        server.createContext("/nototal", exchange -> {
            record(exchange);
            exchange.getResponseHeaders().add("Content-Range", "bytes 0-0/*");
            reply(exchange, 206, new byte[] {CONTENT[0]});
        });
        server.createContext("/type", exchange -> {
            record(exchange);
            exchange.getResponseHeaders().add("Content-Type", "video/mp4");
            serveRange(exchange);
        });
        server.createContext("/missing", exchange -> {
            record(exchange);
            reply(exchange, 404, new byte[0]);
        });
        server.createContext("/broken", exchange -> {
            record(exchange);
            reply(exchange, 503, new byte[0]);
        });
        server.createContext("/hop/", exchange -> {
            record(exchange);
            // /hop/N redirects to /hop/N-1 and /hop/0 to the file.
            int n = Integer.parseInt(exchange.getRequestURI().getPath().substring("/hop/".length()));
            exchange.getResponseHeaders().add("Location", n == 0 ? "/file" : "/hop/" + (n - 1));
            reply(exchange, 302, new byte[0]);
        });
        server.createContext("/nowhere", exchange -> {
            record(exchange);
            reply(exchange, 302, new byte[0]);
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        // The same settings as the shared pool: no redirects, no automatic retries.
        http = HttpClients.custom().disableRedirectHandling().disableAutomaticRetries().build();
        source = new FileSource(http, new UploadProperties(null, null, null, null, null, 30, null, null));
    }

    @AfterEach
    void stop() throws IOException {
        http.close();
        server.stop(0);
    }

    private void record(HttpExchange exchange) {
        seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " "
                + exchange.getRequestHeaders().getFirst("Range"));
    }

    private static void serveRange(HttpExchange exchange) throws IOException {
        String range = exchange.getRequestHeaders().getFirst("Range");
        Matcher m = range == null ? null : Pattern.compile("bytes=(\\d+)-(\\d+)").matcher(range);
        if (m == null || !m.matches()) {
            reply(exchange, 200, CONTENT);
            return;
        }
        int first = Integer.parseInt(m.group(1));
        int last = Math.min(Integer.parseInt(m.group(2)), CONTENT.length - 1);
        exchange.getResponseHeaders().add("Content-Range", "bytes " + first + "-" + last + "/" + CONTENT.length);
        reply(exchange, 206, java.util.Arrays.copyOfRange(CONTENT, first, last + 1));
    }

    private static void reply(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 && status != 200 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
        exchange.close();
    }

    @Test
    void sizeComesFromTheTotalOfAOneByteRangeRequest() {
        assertThat(source.size(base + "/file")).isEqualTo(1000);
        assertThat(seen).containsExactly("GET /file bytes=0-0");
    }

    @Test
    void sizeComesFromContentLengthWhenTheHostIgnoresRange() {
        assertThat(source.size(base + "/norange")).isEqualTo(1000);
    }

    @Test
    void sizeProbeNeverReadsTheBodyOfAHostThatIgnoresRange() throws Exception {
        // The host promises 1 GB, sends 10 bytes and then stalls: draining the body would hang until the timeout.
        try (java.net.ServerSocket raw = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
            Thread host = Thread.ofVirtual().start(() -> {
                try (java.net.Socket socket = raw.accept()) {
                    socket.getInputStream().read(new byte[2048]);
                    OutputStream out = socket.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Length: 1000000000\r\n\r\n0123456789").getBytes());
                    out.flush();
                    done.await(20, java.util.concurrent.TimeUnit.SECONDS);
                } catch (Exception ignored) {
                    // the client went away
                }
            });
            long started = System.nanoTime();
            long size = source.size("http://127.0.0.1:" + raw.getLocalPort() + "/");
            long millis = (System.nanoTime() - started) / 1_000_000;
            done.countDown();
            host.join();
            assertThat(size).isEqualTo(1_000_000_000L);
            assertThat(millis).isLessThan(5000);
        }
    }

    @Test
    void contentTypeIsReadAndDefaultsToOctetStream() {
        assertThat(source.info(base + "/type").type()).isEqualTo("video/mp4");
        assertThat(source.info(base + "/type").size()).isEqualTo(1000);
        assertThat(source.type(base + "/norange")).isEqualTo("application/octet-stream");
    }

    @Test
    void linkWithoutASizeIsRejected() {
        assertThatThrownBy(() -> source.size(base + "/nosize")).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("does not give the size");
    }

    @Test
    void partialAnswerWithoutATotalIsRejected() {
        assertThatThrownBy(() -> source.size(base + "/nototal")).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("does not give the size");
    }

    @Test
    void linkThatRefusesHeadWorksBecauseOnlyGetIsUsed() {
        assertThat(source.size(base + "/file")).isEqualTo(1000);
        assertThat(seen).noneMatch(line -> line.startsWith("HEAD"));
    }

    @Test
    void redirectsAreFollowedUpToFive() {
        assertThat(source.size(base + "/hop/4")).isEqualTo(1000);
        assertThat(seen).hasSize(6);
        assertThat(seen).allMatch(line -> line.endsWith("bytes=0-0"));
    }

    @Test
    void sixthRedirectIsRefused() {
        assertThatThrownBy(() -> source.size(base + "/hop/5")).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("too many times");
    }

    @Test
    void redirectWithoutALocationIsRefused() {
        assertThatThrownBy(() -> source.size(base + "/nowhere")).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("without saying where");
    }

    @Test
    void notFoundIsAnErrorTheCallerCanActOn() {
        assertThatThrownBy(() -> source.size(base + "/missing")).isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("404");
    }

    @Test
    void hostServerErrorIsRetryable() {
        assertThatThrownBy(() -> source.size(base + "/broken")).isInstanceOfSatisfying(PlatformCallException.class,
                e -> assertThat(e.retryable()).isTrue());
    }

    @Test
    void unreachableHostIsANetworkFailureAndTheMessageKeepsTheQueryOut() throws IOException {
        int port;
        try (java.net.ServerSocket free = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = free.getLocalPort();
        }
        String url = "http://127.0.0.1:" + port + "/f.mp4?X-Amz-Signature=topsecret";

        assertThatThrownBy(() -> source.size(url)).isInstanceOfSatisfying(PlatformCallException.class, e -> {
            assertThat(e.isNetwork()).isTrue();
            assertThat(e.getMessage()).doesNotContain("topsecret").contains("/f.mp4");
        });
    }

    @Test
    void addressThatIsNotHttpIsRejectedBeforeAnyRequest() {
        assertThatThrownBy(() -> source.size("file:///etc/hosts")).isInstanceOf(InvalidRequestException.class);
        assertThat(seen).isEmpty();
    }

    @Test
    void openReadsExactlyTheRequestedByteRange() throws IOException {
        try (InputStream in = source.open(base + "/file", 100, 199)) {
            assertThat(in.readAllBytes()).isEqualTo(java.util.Arrays.copyOfRange(CONTENT, 100, 200));
        }
        assertThat(seen).containsExactly("GET /file bytes=100-199");
    }

    @Test
    void hostThatAnswers200ToARangeIsReadFromTheStartAndSkippedAndCutAtTheLastByte() throws IOException {
        try (InputStream in = source.open(base + "/norange", 300, 399)) {
            assertThat(in.readAllBytes()).isEqualTo(java.util.Arrays.copyOfRange(CONTENT, 300, 400));
        }
    }

    @Test
    void openAtTheStartOfAHostThatIgnoresRangeNeedsNoSkip() throws IOException {
        try (InputStream in = source.open(base + "/norange", 0, 9)) {
            assertThat(in.readAllBytes()).isEqualTo(java.util.Arrays.copyOfRange(CONTENT, 0, 10));
        }
    }

    @Test
    void openFollowsRedirectsToo() throws IOException {
        try (InputStream in = source.open(base + "/hop/2", 10, 19)) {
            assertThat(in.readAllBytes()).isEqualTo(java.util.Arrays.copyOfRange(CONTENT, 10, 20));
        }
    }

    @Test
    void openReportsAMissingFile() {
        assertThatThrownBy(() -> source.open(base + "/missing", 0, 9)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void closingAPieceReadFromAHostThatIgnoresRangeDoesNotDrainTheRestOfTheFile() throws Exception {
        try (java.net.ServerSocket raw = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
            Thread host = Thread.ofVirtual().start(() -> {
                try (java.net.Socket socket = raw.accept()) {
                    socket.getInputStream().read(new byte[2048]);
                    OutputStream out = socket.getOutputStream();
                    out.write("HTTP/1.1 200 OK\r\nContent-Length: 1000000000\r\n\r\n0123456789".getBytes());
                    out.flush();
                    done.await(20, java.util.concurrent.TimeUnit.SECONDS);
                } catch (Exception ignored) {
                    // the client went away
                }
            });
            long started = System.nanoTime();
            try (InputStream in = source.open("http://127.0.0.1:" + raw.getLocalPort() + "/", 0, 9)) {
                assertThat(in.readAllBytes()).isEqualTo("0123456789".getBytes());
            }
            long millis = (System.nanoTime() - started) / 1_000_000;
            done.countDown();
            host.join();
            assertThat(millis).isLessThan(5000);
        }
    }
}
