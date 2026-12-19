package com.socialpublisher.cloud.impl.config;

import java.util.concurrent.TimeUnit;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.HeaderElement;
import org.apache.hc.core5.http.message.MessageSupport;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The one connection pool every platform call and file read uses. Sized from the work (a step holds one connection,
 * a file piece two), kept alive, tested before reuse after silence, and never retrying a request by itself: a retry
 * that made a second post is the worker's decision only.
 */
@Configuration
public class HttpClientConfig {
    @Bean(destroyMethod = "close")
    CloseableHttpClient platformHttpClient(HttpProperties p, UploadProperties uploads) {
        PoolingHttpClientConnectionManager pool = PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnTotal(p.maxTotal())
                .setMaxConnPerRoute(p.maxPerRoute())
                .setDefaultConnectionConfig(ConnectionConfig.custom()
                        .setConnectTimeout(Timeout.ofSeconds(p.connectTimeoutSeconds()))
                        .setSocketTimeout(Timeout.ofSeconds(uploads.transferTimeoutSeconds()))
                        .setTimeToLive(TimeValue.ofSeconds(p.timeToLiveSeconds()))
                        .setValidateAfterInactivity(TimeValue.ofMilliseconds(p.validateAfterInactivityMs()))
                        .build())
                .build();
        return HttpClients.custom()
                .setConnectionManager(pool)
                .setDefaultRequestConfig(RequestConfig.custom()
                        .setConnectionRequestTimeout(Timeout.ofSeconds(30))
                        .setResponseTimeout(Timeout.ofSeconds(p.apiTimeoutSeconds()))
                        .build())
                .setKeepAliveStrategy((response, context) -> {
                    var it = MessageSupport.iterate(response, "Keep-Alive");
                    while (it.hasNext()) {
                        HeaderElement e = it.next();
                        if ("timeout".equalsIgnoreCase(e.getName()) && e.getValue() != null) {
                            try {
                                return TimeValue.of(Long.parseLong(e.getValue()), TimeUnit.SECONDS);
                            } catch (NumberFormatException ignored) {
                                // use the default
                            }
                        }
                    }
                    return TimeValue.ofSeconds(p.keepAliveDefaultSeconds());
                })
                .evictExpiredConnections()
                .evictIdleConnections(TimeValue.ofSeconds(p.keepAliveDefaultSeconds()))
                .disableAutomaticRetries()
                .disableRedirectHandling()
                .build();
    }
}
