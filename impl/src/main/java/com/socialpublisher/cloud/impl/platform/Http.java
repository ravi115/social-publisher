package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.TokenSet;
import java.time.Instant;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

final class Http {
    private Http() {
    }

    static MultiValueMap<String, String> form(String... pairs) {
        var form = new LinkedMultiValueMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) form.add(pairs[i], pairs[i + 1]);
        return form;
    }

    static TokenSet tokens(Map<?, ?> body, String previousRefresh) {
        Object expiresIn = body.get("expires_in");
        Object refresh = body.get("refresh_token");
        return new TokenSet(string(body, "access_token"),
                refresh != null ? refresh.toString() : previousRefresh,
                expiresIn instanceof Number n ? Instant.now().plusSeconds(n.longValue()) : null);
    }

    static String string(Map<?, ?> body, String key) {
        Object value = body == null ? null : body.get(key);
        if (value == null) throw new IllegalStateException("Platform response had no '" + key + "'");
        return value.toString();
    }

    /** Polls until the supplier returns true. */
    static void await(String what, Supplier<Boolean> ready) {
        for (int attempt = 0; attempt < 120; attempt++) {
            if (ready.get()) return;
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for " + what, e);
            }
        }
        throw new IllegalStateException("Timed out waiting for " + what);
    }
}
