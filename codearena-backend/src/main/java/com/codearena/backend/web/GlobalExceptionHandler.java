package com.codearena.backend.web;

import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AccountSuspendedException;
import com.codearena.domain.exception.CodeArenaException;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.exception.DuplicateResourceException;
import com.codearena.domain.exception.DuplicateUserException;
import com.codearena.domain.exception.InvalidCredentialsException;
import com.codearena.domain.exception.InvalidTokenException;
import com.codearena.domain.exception.RateLimitExceededException;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.exception.SubmissionStateException;
import com.codearena.domain.exception.UnsafeCodeSubmissionException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String ERROR_TYPE_BASE = "https://codearena.local/errors/";

    @ExceptionHandler({DomainValidationException.class, UnsafeCodeSubmissionException.class})
    public ProblemDetail handleDomainValidation(CodeArenaException ex, HttpServletRequest request) {
        return buildRawProblem(
                ProblemSpec.of(
                        HttpStatus.BAD_REQUEST, "validation-failed", "Validation Failed", ex),
                request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleUploadTooLarge(HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "upload-too-large",
                        "File Too Large",
                        "Uploaded file exceeds maximum permitted size",
                        "SOURCE_TOO_LARGE"),
                request);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ProblemDetail handleRateLimit(
            RateLimitExceededException ex, HttpServletRequest request) {
        return buildRawProblem(
                ProblemSpec.of(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "rate-limit-exceeded",
                        "Rate Limit Exceeded",
                        ex),
                request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleRequestValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        String message =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(err -> err.getField() + ": " + err.getDefaultMessage())
                        .collect(Collectors.joining("; "));
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "validation-failed",
                        "Validation Failed",
                        message,
                        "REQUEST_VALIDATION_FAILED"),
                request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleHandlerMethodValidation(
            HandlerMethodValidationException ex, HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "validation-failed",
                        "Validation Failed",
                        "One or more request elements failed validation",
                        "REQUEST_VALIDATION_FAILED"),
                request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String message = "Invalid value for parameter '" + ex.getName() + "'";
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "validation-failed",
                        "Invalid Parameter",
                        message,
                        "INVALID_QUERY_PARAMETER"),
                request);
    }

    @ExceptionHandler(BindException.class)
    public ProblemDetail handleBindException(BindException ex, HttpServletRequest request) {
        String message =
                ex.getFieldErrors().stream()
                        .map(err -> "Invalid value for parameter '" + err.getField() + "'")
                        .distinct()
                        .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "One or more query parameters are invalid";
        }
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "validation-failed",
                        "Invalid Parameter",
                        message,
                        "INVALID_QUERY_PARAMETER"),
                request);
    }

    @ExceptionHandler({
        MissingServletRequestParameterException.class,
        MissingServletRequestPartException.class
    })
    public ProblemDetail handleMissingParam(HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "validation-failed",
                        "Missing Required Parameter",
                        "A required request parameter or upload part is missing",
                        "MISSING_PARAMETER"),
                request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail handleMethodNotAllowed(HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.METHOD_NOT_ALLOWED,
                        "method-not-allowed",
                        "Method Not Allowed",
                        "HTTP method is not supported for this endpoint",
                        "METHOD_NOT_ALLOWED"),
                request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResource(HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.NOT_FOUND,
                        "not-found",
                        "Resource Not Found",
                        "The requested endpoint does not exist",
                        "RESOURCE_NOT_FOUND"),
                request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleMalformedJson(HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.BAD_REQUEST,
                        "malformed-request",
                        "Malformed Request Body",
                        "Request JSON could not be parsed",
                        "MALFORMED_REQUEST_BODY"),
                request);
    }

    @ExceptionHandler({InvalidCredentialsException.class, InvalidTokenException.class})
    public ProblemDetail handleAuthenticationError(
            CodeArenaException ex, HttpServletRequest request) {
        return buildRawProblem(
                ProblemSpec.of(
                        HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication Failed", ex),
                request);
    }

    @ExceptionHandler({AccountSuspendedException.class, AccessDeniedDomainException.class})
    public ProblemDetail handleDomainForbidden(CodeArenaException ex, HttpServletRequest request) {
        return buildRawProblem(
                ProblemSpec.of(HttpStatus.FORBIDDEN, "forbidden", "Access Denied", ex), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleSecurityForbidden(HttpServletRequest request) {
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.FORBIDDEN,
                        "forbidden",
                        "Access Denied",
                        "You do not have permission to access this resource",
                        "FORBIDDEN"),
                request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return buildRawProblem(
                ProblemSpec.of(HttpStatus.NOT_FOUND, "not-found", "Resource Not Found", ex),
                request);
    }

    @ExceptionHandler({
        DuplicateUserException.class,
        DuplicateResourceException.class,
        SubmissionStateException.class
    })
    public ProblemDetail handleDuplicate(CodeArenaException ex, HttpServletRequest request) {
        return buildRawProblem(
                ProblemSpec.of(HttpStatus.CONFLICT, "conflict", "Resource Conflict", ex), request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        LOG.error("Unhandled server exception at {}", request.getRequestURI(), ex);
        return buildRawProblem(
                new ProblemSpec(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "internal-error",
                        "Internal Server Error",
                        "An unexpected error occurred",
                        "INTERNAL_ERROR"),
                request);
    }

    private ProblemDetail buildRawProblem(ProblemSpec spec, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(spec.status(), spec.detail());
        detail.setType(URI.create(ERROR_TYPE_BASE + spec.slug()));
        detail.setTitle(spec.title());
        detail.setInstance(URI.create(request.getRequestURI()));
        detail.setProperty("errorCode", spec.errorCode());
        detail.setProperty("timestamp", Instant.now().toString());
        return detail;
    }

    private record ProblemSpec(
            HttpStatus status, String slug, String title, String detail, String errorCode) {

        static ProblemSpec of(HttpStatus status, String slug, String title, CodeArenaException ex) {
            return new ProblemSpec(status, slug, title, ex.getMessage(), ex.errorCode());
        }
    }
}
