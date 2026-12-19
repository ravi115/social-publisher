package com.socialpublisher.cloud.impl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The one shared connection pool and the timeouts of the two RestClients on it. */
@ConfigurationProperties("app.http")
public record HttpProperties(Integer maxTotal, Integer maxPerRoute, Integer timeToLiveSeconds,
                             Integer validateAfterInactivityMs, Integer connectTimeoutSeconds,
                             Integer apiTimeoutSeconds, Integer keepAliveDefaultSeconds) {
    public HttpProperties {
        maxTotal = maxTotal == null ? 200 : maxTotal;
        maxPerRoute = maxPerRoute == null ? 100 : maxPerRoute;
        timeToLiveSeconds = timeToLiveSeconds == null ? 600 : timeToLiveSeconds;
        validateAfterInactivityMs = validateAfterInactivityMs == null ? 2000 : validateAfterInactivityMs;
        connectTimeoutSeconds = connectTimeoutSeconds == null ? 10 : connectTimeoutSeconds;
        apiTimeoutSeconds = apiTimeoutSeconds == null ? 60 : apiTimeoutSeconds;
        keepAliveDefaultSeconds = keepAliveDefaultSeconds == null ? 300 : keepAliveDefaultSeconds;
    }
}
