package com.socialpublisher.cloud.api;

import tools.jackson.databind.JsonNode;

/** A platform refused or failed a call. */
public class PlatformCallException extends RuntimeException {
    private final int platformStatus;
    private final JsonNode platformBody;
    private final String userMessage;
    private final boolean network;

    public PlatformCallException(String message, Throwable cause) {
        this(message, cause, 0, null, null, false);
    }

    /** The platform answered with an error: its HTTP status, its JSON body (may be null) and its own message. */
    public PlatformCallException(String message, Throwable cause, int platformStatus, JsonNode platformBody,
                                 String userMessage, boolean network) {
        super(message, cause);
        this.platformStatus = platformStatus;
        this.platformBody = platformBody;
        this.userMessage = userMessage == null ? message : userMessage;
        this.network = network;
    }

    public static PlatformCallException network(String message, Throwable cause) {
        return new PlatformCallException(message, cause, 0, null, null, true);
    }

    /** The HTTP status the platform answered with, or 0 when it did not answer. */
    public int platformStatus() {
        return platformStatus;
    }

    public JsonNode platformBody() {
        return platformBody;
    }

    /** The platform's own user-facing message, or our short one. */
    public String userMessage() {
        return userMessage;
    }

    public boolean isNetwork() {
        return network;
    }

    /** A timeout, a connection failure or a platform 5xx: worth trying again. */
    public boolean retryable() {
        return network || platformStatus >= 500 || platformStatus == 429;
    }
}
