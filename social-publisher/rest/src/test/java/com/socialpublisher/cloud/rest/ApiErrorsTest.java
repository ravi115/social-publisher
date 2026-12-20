package com.socialpublisher.cloud.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformUnavailableException;
import com.socialpublisher.cloud.rest.base.model.InstagramCarouselRequest;
import com.socialpublisher.cloud.rest.base.model.Platform;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

class ApiErrorsTest {
    private final ApiErrors errors = new ApiErrors();

    static class Body {
        @JsonProperty("video_url")
        String videoUrl;
        String plain;
    }

    @SuppressWarnings("unused")
    void endpoint(Body body) {
    }

    @Test
    void invalidRequestIsBadRequest() {
        ProblemDetail p = errors.badRequest(new InvalidRequestException("'video_url' is required"));
        assertThat(p.getStatus()).isEqualTo(400);
        assertThat(p.getDetail()).isEqualTo("'video_url' is required");
    }

    @Test
    void notFoundIsNotFound() {
        assertThat(errors.notFound(new NotFoundException("Account not found")).getStatus()).isEqualTo(404);
    }

    @Test
    void conflictIsConflict() {
        assertThat(errors.conflict(new ConflictException("Already registered")).getStatus()).isEqualTo(409);
    }

    @Test
    void unavailablePlatformIsServiceUnavailable() {
        ProblemDetail p = errors.unavailable(new PlatformUnavailableException("This platform is disabled"));
        assertThat(p.getStatus()).isEqualTo(503);
        assertThat(p.getDetail()).isEqualTo("This platform is disabled");
    }

    @Test
    void platformRefusalKeepsThePlatformsOwnStatus() {
        JsonMapper json = JsonMapper.builder().build();
        var body = json.readTree("{\"error\":{\"message\":\"Invalid token\",\"code\":190}}");
        ProblemDetail p = errors.platformCall(new PlatformCallException("call failed", null, 400, body,
                "Invalid token", false));
        assertThat(p.getStatus()).isEqualTo(400);
        assertThat(p.getProperties()).containsEntry("source", "PLATFORM").containsEntry("platform_status", 400);
        assertThat(p.getProperties()).containsKey("platform_error");
    }

    @Test
    void platformServerErrorIsBadGateway() {
        ProblemDetail p = errors.platformCall(new PlatformCallException("call failed", null, 503, null, "down", false));
        assertThat(p.getStatus()).isEqualTo(502);
        assertThat(p.getProperties()).containsEntry("platform_status", 503);
    }

    @Test
    void platformTimeoutIsBadGatewayWithNetworkSource() {
        ProblemDetail p = errors.platformCall(PlatformCallException.network("timed out", new java.io.IOException()));
        assertThat(p.getStatus()).isEqualTo(502);
        assertThat(p.getProperties()).containsEntry("source", "NETWORK").doesNotContainKey("platform_status");
    }

    @Test
    void unexpectedErrorIsInternalServerErrorWithTheFixedMessageOnly() {
        ProblemDetail p = errors.unexpected(new IllegalStateException("jdbc:h2:file:/data password=hunter2 at Foo.java:42"));
        assertThat(p.getStatus()).isEqualTo(500);
        assertThat(p.getDetail()).isEqualTo(ApiErrors.UNEXPECTED);
        assertThat(p.getDetail()).doesNotContain("hunter2").doesNotContain("jdbc").doesNotContain("Foo.java");
        assertThat(p.getProperties()).isNull();
    }

    @Test
    void unexpectedErrorMessageIsTheSameForEveryException() {
        ProblemDetail a = errors.unexpected(new NullPointerException());
        ProblemDetail b = errors.unexpected(new RuntimeException("something else", new Error("deep cause")));
        assertThat(a.getDetail()).isEqualTo(b.getDetail());
    }

    @Test
    void validationErrorNamesTheFieldByTheCallersJsonName() throws Exception {
        Body target = new Body();
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(target, "body");
        result.addError(new FieldError("body", "videoUrl", "is required"));
        MethodArgumentNotValidException e = new MethodArgumentNotValidException(
                new MethodParameter(getClass().getDeclaredMethod("endpoint", Body.class), 0), result);

        ResponseEntity<Object> response = errors.handleMethodArgumentNotValid(e, new HttpHeaders(),
                HttpStatus.BAD_REQUEST, new ServletWebRequest(new MockHttpServletRequest()));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(((ProblemDetail) response.getBody()).getDetail()).isEqualTo("'video_url' is required");
    }

    @Test
    void validationErrorOfANestedListItemUsesTheJsonNamesAlongTheWholePath() throws Exception {
        InstagramCarouselRequest target = new InstagramCarouselRequest();
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(target, "body");
        result.addError(new FieldError("body", "items[0].imageUrl", "must be a link"));
        result.addError(new FieldError("body", "locationId", "is too long"));
        MethodArgumentNotValidException e = new MethodArgumentNotValidException(
                new MethodParameter(getClass().getDeclaredMethod("endpoint", Body.class), 0), result);

        ResponseEntity<Object> response = errors.handleMethodArgumentNotValid(e, new HttpHeaders(),
                HttpStatus.BAD_REQUEST, new ServletWebRequest(new MockHttpServletRequest()));

        String detail = ((ProblemDetail) response.getBody()).getDetail();
        assertThat(detail).contains("'items[0].image_url' must be a link").contains("'location_id' is too long");
        assertThat(detail).doesNotContain("imageUrl").doesNotContain("locationId");
    }

    @Test
    void jsonNamesKeepsTheJavaNameWhenThereIsNoJsonName() {
        assertThat(JsonNames.of(Body.class, "plain")).isEqualTo("plain");
        assertThat(JsonNames.of(Body.class, "videoUrl")).isEqualTo("video_url");
        assertThat(JsonNames.of(null, "anything")).isEqualTo("anything");
        assertThat(JsonNames.of(Body.class, "unknownField")).isEqualTo("unknownField");
    }

    @Test
    void unknownPlatformInThePathIsBadRequestListingTheSupportedOnes() {
        TypeMismatchException e = new TypeMismatchException("tiktok", Platform.class);
        ResponseEntity<Object> response = errors.handleTypeMismatch(e, new HttpHeaders(), HttpStatus.BAD_REQUEST,
                new ServletWebRequest(new MockHttpServletRequest()));
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        String detail = ((ProblemDetail) response.getBody()).getDetail();
        assertThat(detail).startsWith("Invalid platform type").contains("YOUTUBE", "LINKEDIN", "INSTAGRAM");
    }

    @Test
    void otherTypeMismatchKeepsSpringsOwnBadRequest() {
        TypeMismatchException e = new TypeMismatchException("abc", Integer.class);
        ResponseEntity<Object> response = errors.handleTypeMismatch(e, new HttpHeaders(), HttpStatus.BAD_REQUEST,
                new ServletWebRequest(new MockHttpServletRequest()));
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(List.of(response.getBody())).isNotEmpty();
    }
}
