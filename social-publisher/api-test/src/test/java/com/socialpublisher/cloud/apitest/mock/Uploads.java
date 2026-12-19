package com.socialpublisher.cloud.apitest.mock;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The bytes that arrived at each upload address: how many, and their SHA-256 in order. */
final class Uploads {
    private final Map<String, Upload> byId = new ConcurrentHashMap<>();

    void clear() {
        byId.clear();
    }

    Upload create(String id, String kind, String owner, long expected) {
        Upload u = new Upload(id, kind, owner, expected);
        byId.put(id, u);
        return u;
    }

    Upload get(String id) {
        return byId.get(id);
    }

    List<Map<String, Object>> all() {
        return byId.values().stream().map(Upload::toMap).sorted((a, b) -> a.get("id").toString().compareTo(b.get("id").toString())).toList();
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static final class Upload {
        final String id;
        final String kind;
        final String owner;
        final long expected;
        private final MessageDigest digest = sha256();
        long bytes;
        int pieces;
        long overlapBytes;
        int gaps;
        int resends;
        boolean conflict;
        boolean outOfOrder;
        boolean complete;
        String etag;

        Upload(String id, String kind, String owner, long expected) {
            this.id = id;
            this.kind = kind;
            this.owner = owner;
            this.expected = expected;
        }

        /** Adds bytes at the end. */
        synchronized void append(byte[] data, int off, int len) {
            digest.update(data, off, len);
            bytes += len;
        }

        synchronized String sha256Hex() {
            try {
                return Http.hex(((MessageDigest) digest.clone()).digest());
            } catch (CloneNotSupportedException e) {
                throw new IllegalStateException(e);
            }
        }

        synchronized Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("kind", kind);
            m.put("owner", owner);
            m.put("bytes", bytes);
            m.put("sha256", outOfOrder ? null : sha256Hex());
            m.put("expected_bytes", expected);
            m.put("complete", complete);
            m.put("pieces", pieces);
            m.put("overlap_bytes", overlapBytes);
            m.put("gaps", gaps);
            m.put("resends", resends);
            m.put("conflict", conflict);
            m.put("out_of_order", outOfOrder);
            if (etag != null) {
                m.put("etag", etag);
            }
            return m;
        }
    }
}
