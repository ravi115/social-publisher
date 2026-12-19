package com.socialpublisher.cloud.apitest.mock;

import com.socialpublisher.cloud.apitest.mock.MockState.Call;
import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Serves /files/&lt;mode&gt;/&lt;name&gt;?size=N: the odd hosts LocalStack cannot make.
 * Modes: range (206), no-range (200, Range ignored), get-only (HEAD refused), no-size (no Content-Length).
 * Content is deterministic (see {@link Content}). Query pauseMs and chunk slow the send down.
 */
final class FileHost {
    private static final Pattern RANGE = Pattern.compile("bytes=(\\d*)-(\\d*)");
    private final MockState state;

    FileHost(MockState state) {
        this.state = state;
    }

    HttpResponse handle(HttpRequest r, String path) {
        String[] seg = path.substring("/files/".length()).split("/", 2);
        String mode = seg[0];
        String name = seg.length > 1 ? Http.decode(seg[1]) : "";
        boolean head = r.getMethod().equals("HEAD");
        Call c = state.begin("files", head ? "file_head" : "file_get", r);
        c.field("mode", mode).field("name", name).field("range", r.getHeader("Range"));
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        long size = Http.num(Http.param(r, "size"), -1);
        if (!Map.of("range", 1, "no-range", 1, "get-only", 1, "no-size", 1).containsKey(mode) || name.isEmpty() || size < 0) {
            return c.after(Http.bad(404, "Use /files/<range|no-range|get-only|no-size>/<name>?size=<bytes>"));
        }
        if (head && mode.equals("get-only")) {
            return c.after(Http.json(403, Http.map("error", Http.map("code", "SignatureDoesNotMatch", "message",
                    "HEAD is refused: this link is valid for GET only"))));
        }
        long from = 0;
        long to = size - 1;
        boolean partial = false;
        String range = r.getHeader("Range");
        if (range != null && (mode.equals("range") || mode.equals("get-only"))) {
            Matcher m = RANGE.matcher(range.trim());
            if (m.matches() && !(m.group(1).isEmpty() && m.group(2).isEmpty())) {
                if (m.group(1).isEmpty()) {
                    from = Math.max(0, size - Long.parseLong(m.group(2)));
                } else {
                    from = Long.parseLong(m.group(1));
                    to = m.group(2).isEmpty() ? size - 1 : Math.min(size - 1, Long.parseLong(m.group(2)));
                }
                if (from >= size || from > to) {
                    HttpResponse bad = Http.empty(416, "Content-Range", "bytes */" + size);
                    return c.after(bad);
                }
                partial = true;
            }
        }
        long length = to - from + 1;
        HttpResponse resp = new HttpResponse();
        resp.setStatus(partial ? 206 : 200);
        resp.setHeader("Content-Type", contentType(name));
        if (mode.equals("range") || mode.equals("get-only")) {
            resp.setHeader("Accept-Ranges", "bytes");
        }
        if (partial) {
            resp.setHeader("Content-Range", "bytes " + from + "-" + to + "/" + size);
        }
        boolean sized = !mode.equals("no-size");
        if (sized) {
            resp.setHeader("Content-Length", String.valueOf(length));
        }
        c.field("served_from", from).field("served_to", to).field("served_status", resp.getStatus());
        resp.setBodyStream(new GeneratedStream(name, size, from, length, Http.num(Http.param(r, "pauseMs"), 0),
                (int) Http.num(Http.param(r, "chunk"), 64 * 1024)), sized ? length : -1);
        return c.after(resp);
    }

    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".mp4")) {
            return "video/mp4";
        }
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (n.endsWith(".png")) {
            return "image/png";
        }
        if (n.endsWith(".pdf")) {
            return "application/pdf";
        }
        return "application/octet-stream";
    }

    /** The file's bytes, produced as they are read, with an optional pause per chunk. */
    private static final class GeneratedStream extends InputStream {
        private final String name;
        private final long size;
        private final long pauseMs;
        private final int chunk;
        private long pos;
        private final long end;
        private int sinceChunk;

        GeneratedStream(String name, long size, long from, long length, long pauseMs, int chunk) {
            this.name = name;
            this.size = size;
            this.pos = from;
            this.end = from + length;
            this.pauseMs = pauseMs;
            this.chunk = Math.max(1, chunk);
        }

        @Override
        public int read() throws IOException {
            byte[] one = new byte[1];
            return read(one, 0, 1) < 0 ? -1 : one[0] & 0xff;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (pos >= end) {
                return -1;
            }
            if (pauseMs > 0 && sinceChunk >= chunk) {
                sinceChunk = 0;
                try {
                    Thread.sleep(pauseMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException(e);
                }
            }
            int n = (int) Math.min(Math.min(len, end - pos), pauseMs > 0 ? Math.max(1, chunk - sinceChunk) : len);
            Content.fill(name, size, pos, b, off, n);
            pos += n;
            sinceChunk += n;
            return n;
        }
    }
}
