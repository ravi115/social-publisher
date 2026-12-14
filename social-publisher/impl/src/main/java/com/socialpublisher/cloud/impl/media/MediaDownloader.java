package com.socialpublisher.cloud.impl.media;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Fetches a caller's mediaUrl, so every platform accepts a URL as well as a file. */
@Component
public class MediaDownloader {
    private static final Logger log = LoggerFactory.getLogger(MediaDownloader.class);
    private static final long MAX_BYTES = 500L * 1024 * 1024;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    /** Writes the media to target and returns its content type. */
    public String download(String mediaUrl, Path target) throws IOException {
        URI uri = requirePublicHttps(mediaUrl);
        log.info("Downloading media from {}", uri.getHost());
        try {
            var response = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(10)).build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(target)) {
                if (response.statusCode() != 200) {
                    throw new IllegalArgumentException("mediaUrl answered HTTP " + response.statusCode());
                }
                var buffer = new byte[64 * 1024];
                long total = 0;
                for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                    total += read;
                    if (total > MAX_BYTES) throw new IllegalArgumentException("mediaUrl is larger than 500 MB");
                    out.write(buffer, 0, read);
                }
            }
            return response.headers().firstValue("Content-Type").map(type -> type.split(";")[0].strip())
                    .orElse("application/octet-stream");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading", e);
        }
    }

    /** Refuses addresses inside the server's own network. */
    static URI requirePublicHttps(String mediaUrl) throws IOException {
        URI uri = URI.create(mediaUrl);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("mediaUrl must be an https address");
        }
        for (InetAddress a : InetAddress.getAllByName(uri.getHost())) {
            byte[] b = a.getAddress();
            boolean uniqueLocal = a instanceof Inet6Address && (b[0] & 0xfe) == 0xfc;
            boolean sharedRange = b.length == 4 && (b[0] & 0xff) == 100 && (b[1] & 0xc0) == 64;
            if (a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || a.isAnyLocalAddress()
                    || a.isMulticastAddress() || uniqueLocal || sharedRange) {
                throw new IllegalArgumentException("mediaUrl must point to a public address");
            }
        }
        return uri;
    }
}
