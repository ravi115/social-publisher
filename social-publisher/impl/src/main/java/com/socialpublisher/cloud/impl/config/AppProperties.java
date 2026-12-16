package com.socialpublisher.cloud.impl.config;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PlatformUrls;
import java.net.URI;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param oauthRedirectBase HTTPS address the platforms send users back to, ending in the context path
 * @param uiUrl where the browser goes after a sign-in; defaults to the root of oauthRedirectBase
 * @param platforms each platform's addresses
 */
@ConfigurationProperties("app")
public record AppProperties(String apiKey, String encryptionKey, String oauthRedirectBase, String uiUrl,
                            Map<PlatformType, PlatformUrls> platforms) {

    public AppProperties {
        if (oauthRedirectBase == null || !oauthRedirectBase.startsWith("https://")) {
            throw new IllegalStateException("OAUTH_REDIRECT_BASE must be set to an https:// address");
        }
        oauthRedirectBase = oauthRedirectBase.replaceAll("/+$", "");
        if (uiUrl == null || uiUrl.isBlank()) {
            uiUrl = URI.create(oauthRedirectBase).resolve("/").toString();
        }
    }

    public String callbackUrl(PlatformType platform) {
        return oauthRedirectBase + "/callback/" + platform.name().toLowerCase(java.util.Locale.ROOT);
    }
}
