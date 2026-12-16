package com.socialpublisher.cloud.rest;

import jakarta.servlet.http.HttpServletRequest;

/** Decides whether a request may reach the API. Replace the implementation to change how callers sign in. */
public interface RequestAuthenticator {
    boolean authenticate(HttpServletRequest request);
}
