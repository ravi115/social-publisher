package com.socialpublisher.cloud.impl.file;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.impl.client.PlatformClientFactory;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Reads the caller's file link. It works with any host that answers GET, including pre-signed
 * S3 and R2 links, which refuse HEAD. The size comes from a one-byte range request; a host that
 * ignores Range answers with the whole file and its Content-Length. Pieces are read with Range;
 * a host that answers 200 to a range is read from the start and skipped.
 */
@Component
public class FileSource {

    private static final Pattern TOTAL = Pattern.compile("/(\\d+)\\s*$");

    private final RestClient transfer;

    public FileSource(PlatformClientFactory factory) {
        this.transfer = factory.transferClient();
    }

    /** Size and content type of the file. */
    public record Info(long size, String type) {
    }

    public Info info(String url) {
        URI uri = uri(url);
        try {
            return transfer.get().uri(uri).header(HttpHeaders.RANGE, "bytes=0-0").exchange((request, response) -> {
                try (response) {
                    HttpStatusCode status = response.getStatusCode();
                    HttpHeaders headers = response.getHeaders();
                    String type = headers.getContentType() == null ? "application/octet-stream"
                            : headers.getContentType().toString();
                    if (status.value() == 206) {
                        String range = headers.getFirst(HttpHeaders.CONTENT_RANGE);
                        Matcher m = range == null ? null : TOTAL.matcher(range);
                        if (m != null && m.find()) {
                            return new Info(Long.parseLong(m.group(1)), type);
                        }
                    } else if (status.value() == 200 && headers.getContentLength() >= 0) {
                        return new Info(headers.getContentLength(), type);
                    } else if (status.is4xxClientError() || status.is5xxServerError()) {
                        throw failed(status.value());
                    }
                    throw new InvalidRequestException(
                            "The file link does not give the size of the file: " + describe(uri));
                }
            });
        } catch (ResourceAccessException e) {
            throw PlatformCallException.network("The file link could not be reached: " + describe(uri), e);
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
        URI uri = uri(url);
        long length = last - first + 1;
        try {
            return transfer.get().uri(uri).header(HttpHeaders.RANGE, "bytes=" + first + "-" + last)
                    .exchange((request, response) -> {
                        int status = response.getStatusCode().value();
                        if (status != 206 && status != 200) {
                            response.close();
                            throw failed(status);
                        }
                        InputStream body = response.getBody();
                        if (status == 200 && first > 0) {
                            body.skipNBytes(first);
                        }
                        return new Limited(body, response, length);
                    }, false);
        } catch (ResourceAccessException e) {
            throw PlatformCallException.network("The file link could not be read: " + describe(uri), e);
        }
    }

    private static URI uri(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("The file link is not a valid address");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equals("https") || scheme.equals("http")) || uri.getHost() == null) {
            throw new InvalidRequestException("The file link must be an http or https address");
        }
        return uri;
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

    /** At most {@code remaining} bytes; closing it closes the response. */
    private static final class Limited extends InputStream {
        private final InputStream in;
        private final AutoCloseable response;
        private long remaining;

        Limited(InputStream in, AutoCloseable response, long remaining) {
            this.in = in;
            this.response = response;
            this.remaining = remaining;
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
            try {
                in.close();
                response.close();
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException(e);
            }
        }
    }
}
