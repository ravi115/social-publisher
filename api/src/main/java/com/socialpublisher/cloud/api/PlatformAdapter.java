package com.socialpublisher.cloud.api;

/** Implement this and annotate with @Component to add a platform. */
public interface PlatformAdapter {
    Platform platform();

    /** True when the developer app's client id and secret are set. */
    boolean configured();

    String authorizationUrl(String state, String redirectUri);

    TokenSet exchangeCode(String code, String redirectUri);

    TokenSet refresh(TokenSet current);

    /** Turns a token pasted from a developer dashboard into a stored token set. */
    default TokenSet adopt(String accessToken) {
        return new TokenSet(accessToken, null, null);
    }

    Profile profile(TokenSet tokens);

    /** Rejects unsupported input before anything is sent. Throws IllegalArgumentException. */
    void validate(PublishCommand command);

    /** Publishes and returns the platform's id for the new post. */
    String publish(TokenSet tokens, Profile account, PublishCommand command);
}
