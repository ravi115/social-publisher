package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.SignInResult;
import com.socialpublisher.cloud.api.SignInService;
import com.socialpublisher.cloud.api.SignInStart;
import com.socialpublisher.cloud.rest.base.api.LoginApi;
import com.socialpublisher.cloud.rest.base.model.Platform;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
public class LoginController implements LoginApi {
    private static final Logger log = LoggerFactory.getLogger(LoginController.class);
    private static final String COOKIE = "oauth_state";

    private final SignInService signInService;
    private final com.socialpublisher.cloud.impl.config.AppProperties properties;
    private final String contextPath;

    public LoginController(SignInService signInService, com.socialpublisher.cloud.impl.config.AppProperties properties,
                           @Value("${server.servlet.context-path}") String contextPath) {
        this.signInService = signInService;
        this.properties = properties;
        this.contextPath = contextPath;
    }

    @Override
    public ResponseEntity<com.socialpublisher.cloud.rest.base.model.SignInStart> startSignIn(Platform platform) {
        SignInStart start = signInService.start(Models.type(platform));
        var body = new com.socialpublisher.cloud.rest.base.model.SignInStart();
        body.setAuthorizationUrl(start.authorizationUrl());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie(start.state(), Duration.ofMinutes(10))).body(body);
    }

    @Override
    public ResponseEntity<Void> completeSignIn(Platform platform, String code, String state, String error,
                                               String oauthState) {
        PlatformType type = Models.type(platform);
        String query;
        String value;
        try {
            SignInResult result = signInService.complete(type, code, state, error, oauthState);
            query = result == SignInResult.CONNECTED ? "connected" : "error";
            value = result == SignInResult.CONNECTED ? type.name() : result.name().toLowerCase(Locale.ROOT);
        } catch (RuntimeException e) {
            // The user is in a browser: send them back to the page rather than to an error body.
            log.error("Sign-in for {} failed", type, e);
            query = "error";
            value = "server";
        }
        URI page = UriComponentsBuilder.fromUriString(properties.uiUrl()).queryParam(query, value)
                .queryParam("platform", type.name()).build().toUri();
        return ResponseEntity.status(HttpStatus.FOUND).location(page)
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(true).sameSite("Lax")
                .path(contextPath).maxAge(maxAge).build().toString();
    }
}
