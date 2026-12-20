package com.socialpublisher.cloud.impl.file;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.upload.RequestFields;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.io.CloseMode;
import org.apache.hc.core5.io.ModalCloseable;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.util.Timeout;
import org.springframework.stereotype.Component;

/**
 * Reads the caller's file link. It works with any host that answers GET, including pre-signed S3 and R2 links,
 * which refuse HEAD. The size comes from a one-byte range request; a host that ignores Range answers with the
 * whole file and its Content-Length. A piece is a GET with Range; a host that answers 200 to a range is read from
 * the start and skipped. A response that is not read to its end is dropped with its connection, never drained:
 * draining would download a whole file to answer "how big is it".
 */
@Component
public class FileSource {
    private static final Pattern TOTAL = Pattern.compile("/(\\d+)\\s*$");
    private static final int MAX_REDIRECTS = 5;

    private final CloseableHttpClient http;
    private final RequestConfig config;

    public FileSource(CloseableHttpClient http, UploadProperties properties) {
        this.http = http;
        this.config = RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofSeconds(30))
                .setResponseTimeout(Timeout.ofSeconds(properties.transferTimeoutSeconds()))
                .setRedirectsEnabled(false)
                .build();
    }

    /** Size and content type of the file. */
    public record Info(long size, String type) {
    }

    public Info info(String url) {
        URI uri = RequestFields.address(url);
        ClassicHttpResponse response = null;
        boolean wholeFileAnswer = false;
        try {
            response = get(uri, "bytes=0-0");
            int status = response.getCode();
            String type = response.getFirstHeader("Content-Type") == null ? "application/octet-stream"
                    : response.getFirstHeader("Content-Type").getValue();
            if (status == 206) {
                Header range = response.getFirstHeader("Content-Range");
                Matcher m = range == null ? null : TOTAL.matcher(range.getValue());
                if (m != null && m.find()) {
                    return new Info(Long.parseLong(m.group(1)), type);
                }
            } else if (status == 200) {
                HttpEntity entity = response.getEntity();
                if (entity != null && entity.getContentLength() >= 0) {
                    wholeFileAnswer = true;
                    return new Info(entity.getContentLength(), type);
                }
            } else {
                throw failed(status);
            }
            throw new InvalidRequestException("The file link does not give the size of the file: " + describe(uri));
        } catch (IOException e) {
            throw PlatformCallException.network("The file link could not be reached: " + describe(uri), e);
        } finally {
            // A close would read the rest of a whole-file answer to reuse the connection: drop it instead.
            if (wholeFileAnswer) {
                drop(response);
            } else {
                close(response);
            }
        }
    }

    public long size(String url) {
        return info(url).size();
    }

    public String type(String url) {
        return info(url).type();
    }

    /** Bytes first..last inclusive. The caller closes the stream. */
    public InputStream open(String url, long first, long last) {
        URI uri = RequestFields.address(url);
        ClassicHttpResponse response = null;
        try {
            response = get(uri, "bytes=" + first + "-" + last);
            int status = response.getCode();
            if (status != 206 && status != 200) {
                throw failed(status);
            }
            InputStream body = response.getEntity().getContent();
            if (status == 200 && first > 0) {
                body.skipNBytes(first);
            }
            return new Limited(body, response, last - first + 1, status == 206);
        } catch (IOException e) {
            close(response);
            throw PlatformCallException.network("The file link could not be read: " + describe(uri), e);
        } catch (RuntimeException e) {
            close(response);
            throw e;
        }
    }

    /** A GET that follows a few redirects itself (the shared client does not, so a POST is never replayed). */
    private ClassicHttpResponse get(URI start, String range) throws IOException {
        URI uri = start;
        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            HttpGet request = new HttpGet(uri);
            request.setConfig(config);
            request.setHeader("Range", range);
            ClassicHttpResponse response = http.executeOpen(null, request, null);
            int status = response.getCode();
            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                Header location = response.getFirstHeader("Location");
                close(response);
                if (location == null) {
                    throw new InvalidRequestException("The file link redirects without saying where");
                }
                uri = RequestFields.address(uri.resolve(location.getValue()).toString());
                continue;
            }
            return response;
        }
        throw new InvalidRequestException("The file link redirects too many times: " + describe(start));
    }

    /** Closes the connection at once without reading what is left of the body. */
    private static void drop(ClassicHttpResponse response) {
        if (response instanceof ModalCloseable modal) {
            modal.close(CloseMode.IMMEDIATE);
        } else {
            close(response);
        }
    }

    private static void close(ClassicHttpResponse response) {
        if (response != null) {
            try {
                response.close();
            } catch (IOException ignored) {
                // nothing more to release
            }
        }
    }

    /** The host and path only: a pre-signed link carries its secret in the query. */
    private static String describe(URI uri) {
        return uri.getHost() + uri.getRawPath();
    }

    private static RuntimeException failed(int status) {
        if (status >= 500 || status == 408 || status == 429) {
            return new PlatformCallException("The file host answered " + status, null, status, null, null, false);
        }
        return new InvalidRequestException("The file link answered " + status
                + ". It must be readable with GET and not have expired");
    }

    /** At most {@code remaining} bytes. Closing it drops the connection without reading what is left. */
    private static final class Limited extends InputStream {
        private final InputStream in;
        private final ClassicHttpResponse response;
        private final boolean exact;
        private long remaining;

        /** exact: the host sent only the range, so once it is read the response has nothing left to drain. */
        Limited(InputStream in, ClassicHttpResponse response, long remaining, boolean exact) {
            this.in = in;
            this.response = response;
            this.remaining = remaining;
            this.exact = exact;
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int b = in.read();
            if (b >= 0) {
                remaining--;
            }
            return b;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int n = in.read(buffer, offset, (int) Math.min(length, remaining));
            if (n > 0) {
                remaining -= n;
            }
            return n;
        }

        @Override
        public void close() throws IOException {
            if (exact && remaining <= 0) {
                response.close();
            } else {
                // close() would read the rest of the body first, which may be a whole file.
                drop(response);
            }
        }
    }
}
