package com.socialpublisher.cloud.api;

import java.time.Duration;

/** Implement this and annotate with @Component to add a platform. */
public interface PlatformAdapter {
    Platform platform();

    /** True when the developer app's client id and secret are set. */
    boolean configured();

    String authorizationUrl(String state, String redirectUri);

    TokenSet exchangeCode(String code, String redirectUri);

    TokenSet refresh(TokenSet current);

    /** How long before expiry the token is renewed. */
    Duration refreshWindow();

    /** True when the platform downloads media from a URL instead of receiving the bytes. */
    default boolean requiresMediaUrl() {
        return false;
    }

    Profile profile(TokenSet tokens);

    /** Rejects unsupported input before anything is sent. Throws IllegalArgumentException. */
    void validate(PublishCommand command);

    /** Publishes and returns the platform's id for the new post. */
    String publish(TokenSet tokens, Profile account, PublishCommand command);
}
