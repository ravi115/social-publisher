package com.socialpublisher.cloud.apitest.mock;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Deterministic file content: pseudo-random bytes from the file's name and size, readable at any
 * offset, so a range can be served and a test can compute the SHA-256 without keeping the file.
 */
public final class Content {
    private Content() {
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, Long> SEEDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Computed once per file: fill is called for every small read of a streamed body. */
    private static long seed(String name, long size) {
        return SEEDS.computeIfAbsent(name + ":" + size, k -> computeSeed(name, size));
    }

    private static long computeSeed(String name, long size) {
        byte[] h = Uploads.sha256().digest((name + ":" + size).getBytes(StandardCharsets.UTF_8));
        long s = 0;
        for (int i = 0; i < 8; i++) {
            s = (s << 8) | (h[i] & 0xff);
        }
        return s;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    /** Fills buf[off, off+len) with the file's bytes starting at position pos. */
    public static void fill(String name, long size, long pos, byte[] buf, int off, int len) {
        long seed = seed(name, size);
        long p = pos;
        int i = 0;
        while (i < len) {
            long block = mix(seed + (p >>> 3) * 0x9e3779b97f4a7c15L);
            for (int shift = (int) (p & 7); shift < 8 && i < len; shift++, i++, p++) {
                buf[off + i] = (byte) (block >>> (shift * 8));
            }
        }
    }

    public static String sha256(String name, long size) {
        MessageDigest d = Uploads.sha256();
        byte[] buf = new byte[1 << 20];
        for (long pos = 0; pos < size; pos += buf.length) {
            int n = (int) Math.min(buf.length, size - pos);
            fill(name, size, pos, buf, 0, n);
            d.update(buf, 0, n);
        }
        return Http.hex(d.digest());
    }

    /** The bytes from pos to pos+len, for a test that needs them in memory. */
    public static byte[] bytes(String name, long size, long pos, int len) {
        byte[] b = new byte[len];
        fill(name, size, pos, b, 0, len);
        return b;
    }
}
