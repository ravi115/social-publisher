package com.socialpublisher.cloud.apitest.mock;

import com.socialpublisher.cloud.apitest.mock.MockState.Container;
import com.socialpublisher.cloud.apitest.mock.Uploads.Upload;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Instagram reads a reel's video_url itself. With the fault kind fetch the mock does the same: one plain GET of the
 * link, streamed into the SHA-256 of the container's upload record (GET /mock/received?upload=container id), while the
 * container answers IN_PROGRESS. Params: connect (host:port to open instead of the link's host, keeping its Host
 * header, so a link signed for local-localstack:4566 is read from the test machine), maxBytes (the platform's size
 * limit: a bigger file ends the container in ERROR before its body is read), cutAt (the download breaks after that
 * many bytes, as when the host drops the connection), minSeconds (the container stays IN_PROGRESS at least that long).
 */
final class VideoFetch {
    static final String TOO_LARGE = "Error: The video file is too large for a reel";
    static final String NOT_FETCHED = "Error: The media could not be fetched from the URI";

    private VideoFetch() {
    }

    static void run(MockState state, Container k, String link, Map<String, Object> params) {
        Upload u = state.uploads.create(k.id, "instagram-video", k.userId, -1);
        String error = null;
        try {
            error = read(link, u, Http.str(params.get("connect")), Http.num(params.get("maxBytes"), -1),
                    Http.num(params.get("cutAt"), -1));
        } catch (IOException | RuntimeException e) {
            error = NOT_FETCHED + " (" + e.getMessage() + ")";
        }
        synchronized (state) {
            if (error == null) {
                u.complete = true;
                k.finalStatus = "FINISHED";
            } else {
                k.finalStatus = "ERROR";
                k.message = error;
            }
            k.fetching = false;
        }
    }

    /** Null when the whole file was read, else the container's error. */
    private static String read(String link, Upload u, String connect, long maxBytes, long cutAt) throws IOException {
        URI uri = URI.create(link);
        int port = uri.getPort() > 0 ? uri.getPort() : 80;
        String host = uri.getHost();
        if (connect != null) {
            int colon = connect.lastIndexOf(':');
            host = connect.substring(0, colon);
            port = Integer.parseInt(connect.substring(colon + 1));
        }
        try (Socket socket = new Socket(host, port)) {
            socket.setSoTimeout(60_000);
            OutputStream out = socket.getOutputStream();
            String target = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            out.write(("GET " + target + " HTTP/1.1\r\nHost: " + uri.getRawAuthority() + "\r\nUser-Agent: facebookexternalhit/1.1\r\n"
                    + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            out.flush();
            InputStream in = new BufferedInputStream(socket.getInputStream(), 1 << 16);
            String statusLine = line(in);
            long length = -1;
            boolean chunked = false;
            for (String h = line(in); !h.isEmpty(); h = line(in)) {
                String lower = h.toLowerCase(Locale.ROOT);
                if (lower.startsWith("content-length:")) {
                    length = Long.parseLong(h.substring(15).trim());
                } else if (lower.startsWith("transfer-encoding:") && lower.contains("chunked")) {
                    chunked = true;
                }
            }
            String[] status = statusLine.split(" ");
            if (status.length < 2 || !status[1].equals("200")) {
                return NOT_FETCHED + " (the host answered " + statusLine + ")";
            }
            if (chunked || length < 0) {
                return NOT_FETCHED + " (no Content-Length)";
            }
            synchronized (u) {
                u.pieces = 1;
            }
            if (maxBytes >= 0 && length > maxBytes) {
                return TOO_LARGE + " (" + length + " bytes; the limit is " + maxBytes + ")";
            }
            byte[] buffer = new byte[1 << 20];
            long got = 0;
            while (got < length) {
                int want = (int) Math.min(buffer.length, length - got);
                if (cutAt >= 0) {
                    if (got >= cutAt) {
                        return NOT_FETCHED + " (the connection was closed after " + got + " of " + length + " bytes)";
                    }
                    want = (int) Math.min(want, cutAt - got);
                }
                int n = in.read(buffer, 0, want);
                if (n < 0) {
                    return NOT_FETCHED + " (the connection was closed after " + got + " of " + length + " bytes)";
                }
                u.append(buffer, 0, n);
                got += n;
            }
            return null;
        }
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int c = in.read(); c >= 0 && c != '\n'; c = in.read()) {
            if (c != '\r') {
                b.write(c);
            }
        }
        return b.toString(StandardCharsets.US_ASCII);
    }
}
