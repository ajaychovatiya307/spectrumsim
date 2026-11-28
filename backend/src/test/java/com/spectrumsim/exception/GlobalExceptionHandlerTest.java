package com.spectrumsim.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.spectrumsim.dto.ErrorResponse;
import java.lang.reflect.Method;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Plain unit tests: no Spring context, the handler is called directly. */
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("GET", "/api/v1/projects/42");
    }

    @Test
    void resourceNotFoundReturns404WithMessage() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotFound(ResourceNotFoundException.of("Project", 42), request);

        assertError(response, HttpStatus.NOT_FOUND, "Project 42 not found");
    }

    @Test
    void validationErrorListsEveryInvalidFieldSorted() throws Exception {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "name", "must not be blank"));
        bindingResult.addError(new FieldError("request", "latitude", "must be less than or equal to 90"));
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(sampleParameter(), bindingResult);

        ResponseEntity<ErrorResponse> response = handler.handleValidation(ex, request);

        assertError(response, HttpStatus.BAD_REQUEST,
                "latitude: must be less than or equal to 90; name: must not be blank");
    }

    @Test
    void unreadableBodyReturns400() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "JSON parse error", new ServletServerHttpRequest(request));

        ResponseEntity<ErrorResponse> response = handler.handleUnreadableBody(ex, request);

        assertError(response, HttpStatus.BAD_REQUEST, "Request body is missing or malformed");
    }

    @Test
    void typeMismatchNamesTheParameterAndValue() throws Exception {
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
                "abc", Long.class, "id", sampleParameter(), new NumberFormatException());

        ResponseEntity<ErrorResponse> response = handler.handleTypeMismatch(ex, request);

        assertError(response, HttpStatus.BAD_REQUEST, "Invalid value 'abc' for parameter 'id'");
    }

    @Test
    void unknownEndpointReturns404() {
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "/api/v1/projects/42", "");

        ResponseEntity<ErrorResponse> response = handler.handleNoResource(ex, request);

        assertError(response, HttpStatus.NOT_FOUND, "No endpoint GET /api/v1/projects/42");
    }

    @Test
    void unsupportedMethodReturns405() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("DELETE"), request);

        assertError(response, HttpStatus.METHOD_NOT_ALLOWED, "Method DELETE is not supported for this endpoint");
    }

    @Test
    void unexpectedErrorReturns500WithoutLeakingDetails() {
        RuntimeException ex = new RuntimeException("password=secret in a stack trace");

        ResponseEntity<ErrorResponse> response = handler.handleUnexpected(ex, request);

        assertError(response, HttpStatus.INTERNAL_SERVER_ERROR, GlobalExceptionHandler.GENERIC_ERROR_MESSAGE);
        assertThat(response.getBody().message()).doesNotContain("secret");
    }

    /** Every error must have all five standard fields filled. */
    private void assertError(ResponseEntity<ErrorResponse> response, HttpStatus status, String message) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        ErrorResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.timestamp()).isNotNull();
        assertThat(body.status()).isEqualTo(status.value());
        assertThat(body.error()).isEqualTo(status.getReasonPhrase());
        assertThat(body.message()).isEqualTo(message);
        assertThat(body.path()).isEqualTo("/api/v1/projects/42");
    }

    /** Spring's exceptions need a MethodParameter; any method works for these tests. */
    private static MethodParameter sampleParameter() throws NoSuchMethodException {
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("sampleEndpoint", Long.class);
        return new MethodParameter(method, 0);
    }

    @SuppressWarnings("unused")
    private void sampleEndpoint(Long id) {
    }
}
