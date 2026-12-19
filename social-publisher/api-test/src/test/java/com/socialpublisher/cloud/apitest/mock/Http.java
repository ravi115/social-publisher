package com.socialpublisher.cloud.apitest.mock;

import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;
import net.minidev.json.JSONValue;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small helpers shared by the platform mocks: requests in, JSON answers out. */
final class Http {
    private Http() {
    }

    static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            m.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return m;
    }

    static List<Object> list(Object... items) {
        return new ArrayList<>(List.of(items));
    }

    static Object parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return JSONValue.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    static List<Object> asList(Object o) {
        return o instanceof List<?> l ? (List<Object>) l : new ArrayList<>();
    }

    static String str(Object o) {
        return o == null ? null : o.toString();
    }

    static long num(Object o, long dflt) {
        if (o instanceof Number n) {
            return n.longValue();
        }
        try {
            return o == null ? dflt : Long.parseLong(o.toString().trim());
        } catch (NumberFormatException e) {
            return dflt;
        }
    }

    static String toJson(Object o) {
        return JSONValue.toJSONString(o);
    }

    /** JSON body as a map; empty when there is none. */
    static Map<String, Object> bodyMap(HttpRequest r) {
        byte[] b = r.getBody();
        if (b == null || b.length == 0) {
            return new LinkedHashMap<>();
        }
        return asMap(parse(new String(b, StandardCharsets.UTF_8)));
    }

    /** Query, form or top-level JSON field, in that order. */
    static String field(HttpRequest r, String name) {
        String v = param(r, name);
        if (v != null) {
            return v;
        }
        String type = r.getContentType();
        byte[] b = r.getBody();
        if (b == null || b.length == 0) {
            return null;
        }
        String text = new String(b, StandardCharsets.UTF_8);
        if (type != null && type.contains("json")) {
            return str(asMap(parse(text)).get(name));
        }
        if (type != null && type.contains("x-www-form-urlencoded")) {
            for (String pair : text.split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0 && decode(pair.substring(0, eq)).equals(name)) {
                    return decode(pair.substring(eq + 1));
                }
            }
        }
        return null;
    }

    static String param(HttpRequest r, String name) {
        return r.getParam(name);
    }

    static String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    /** The request path without its query, as sent (not decoded). */
    static String path(HttpRequest r) {
        String p = r.getPath();
        int q = p.indexOf('?');
        return q < 0 ? p : p.substring(0, q);
    }

    static String query(HttpRequest r) {
        Map<String, List<String>> params = r.getParams();
        if (params == null || params.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        params.forEach((k, v) -> {
            if (!sb.isEmpty()) {
                sb.append('&');
            }
            sb.append(k).append('=').append(v == null || v.isEmpty() ? "" : v.getFirst());
        });
        return sb.toString();
    }

    static String host(HttpRequest r) {
        String h = r.getHeader("Host");
        return h == null ? "localhost" : h;
    }

    static String base(HttpRequest r) {
        return "http://" + host(r);
    }

    static String bearer(HttpRequest r) {
        String h = r.getHeader("Authorization");
        if (h == null) {
            return null;
        }
        int sp = h.indexOf(' ');
        return sp < 0 ? h : h.substring(sp + 1);
    }

    static HttpResponse json(int status, Object body) {
        return HttpResponse.json(status, body);
    }

    static HttpResponse empty(int status, String... headers) {
        HttpResponse r = new HttpResponse();
        r.setStatus(status);
        for (int i = 0; i < headers.length; i += 2) {
            r.setHeader(headers[i], headers[i + 1]);
        }
        return r;
    }

    static HttpResponse reset() {
        HttpResponse r = new HttpResponse();
        r.setStatus(500);
        r.setResetConnection(true);
        return r;
    }

    static HttpResponse bad(int status, String message) {
        return json(status, map("error", map("code", status, "message", message)));
    }

    /** The Graph API's error shape. */
    static HttpResponse graphError(int status, int code, String message) {
        return json(status, map("error", map("message", message, "type", "OAuthException", "code", code, "fbtrace_id", "mock")));
    }

    static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        }
        return sb.toString();
    }
}
