package com.socialpublisher.cloud.impl.client;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.AbstractResource;

/** A stream with a known length, so the request carries Content-Length and is not sent chunked. */
final class SizedStream extends AbstractResource {
    private final InputStream in;
    private final long length;

    SizedStream(InputStream in, long length) {
        this.in = in;
        this.length = length;
    }

    @Override
    public String getDescription() {
        return "stream";
    }

    @Override
    public InputStream getInputStream() {
        return in;
    }

    @Override
    public long contentLength() throws IOException {
        return length;
    }

    @Override
    public boolean isOpen() {
        return true;
    }
}
