package com.socialpublisher.cloud.apitest.mock;

import io.karatelabs.core.MockHandler;
import io.karatelabs.gherkin.Feature;
import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;
import io.karatelabs.http.HttpServer;

/**
 * The fake YouTube, LinkedIn and Instagram on one port, plus the control API and the file host.
 *
 * <p>It runs on Karate's own HTTP server, in the JVM of the tests. The sign-in calls are still answered by
 * {@code platforms-mock.feature}; everything with state (uploads, containers, posts, faults) is Java, because
 * a Karate mock handles one request at a time and cannot hold an answer, drop a connection or count bytes.
 */
public final class MockPlatform implements AutoCloseable {
    private final MockState state = new MockState();
    private final InstagramMock instagram = new InstagramMock(state);
    private final YouTubeMock youtube = new YouTubeMock(state);
    private final LinkedInMock linkedin = new LinkedInMock(state);
    private final FileHost files = new FileHost(state);
    private final ControlApi control = new ControlApi(state, instagram, youtube, linkedin);
    private final MockHandler signIn = new MockHandler(Feature.read("classpath:platforms-mock.feature"));
    private final HttpServer server;

    private MockPlatform(int port) {
        server = HttpServer.builder().host("0.0.0.0").port(port).maxContentLength(Integer.MAX_VALUE - 8).handler(this::handle).start();
    }

    /** Starts on the port; 0 picks a free one. */
    public static MockPlatform start(int port) {
        return new MockPlatform(port);
    }

    public int port() {
        return server.getPort();
    }

    public String url() {
        return "http://localhost:" + port();
    }

    public void stop() {
        server.stopAndWait();
    }

    @Override
    public void close() {
        stop();
    }

    private HttpResponse handle(HttpRequest r) {
        String path = Http.path(r);
        try {
            if (path.startsWith("/mock/")) {
                return control.handle(r, path);
            }
            if (path.startsWith("/files/")) {
                return files.handle(r, path);
            }
            if (path.startsWith("/v27.0/") && !InstagramMock.isSignIn(path)) {
                return instagram.handle(r, path);
            }
            if (youtube.handles(path, r)) {
                return youtube.handle(r, path);
            }
            if (linkedin.handles(path)) {
                return linkedin.handle(r, path);
            }
            return signIn.apply(r);
        } catch (RuntimeException e) {
            e.printStackTrace();
            return Http.bad(500, "mock failure: " + e);
        }
    }
}
