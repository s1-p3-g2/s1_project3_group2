package org.example.backend.duck;

import java.net.URI;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/**
 * RFC 9457 Problem Details responses for duck endpoints.
 * scoped in order to not mess with others
 */
//I need it to exist currently not be perfect, and it would be eye aching to pick them out
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
@RestControllerAdvice(assignableTypes = DuckController.class)
public class DuckExceptionHandler {

    private static final String PROBLEM_BASE = "urn:ratemyduck:problem:duck-";

    /**
     * Handles bad responses
     * @param exception
     * @return
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        String detail = exception.getReason();
        return problem(status, detail == null || detail.isBlank() ? status.toString() : detail);
    }

    /**
     * Handles 401 errors
     * @param exception
     * @return
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleUnauthenticated(AuthenticationException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "Authentication is required to access this resource.");
    }

    /**
     * Handles 403 errors
     * @param exception
     * @return
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(AccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "You are not authorized to access this resource.");
    }

    /**
     * Handles bad input information
     * @param exception
     * @return
     */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(Exception exception) {
        String detail = exception instanceof HttpMessageNotReadableException
                ? "The duck request body is malformed or missing."
                : "The duck request is invalid.";
        return problem(HttpStatus.BAD_REQUEST, detail);
    }

    /**
     * Handles 404 error
     * @param exception
     * @return
     */
    @ExceptionHandler(EmptyResultDataAccessException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(EmptyResultDataAccessException exception) {
        return problem(HttpStatus.NOT_FOUND, "No duck exists with the requested duck_id.");
    }

    /**
     * Handles 500 error
     * @param exception
     * @return
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDatabaseError(DataAccessException exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "The duck could not be processed.");
    }

    /**
     * Handles 500 error
     * @param exception
     * @return
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedError(Exception exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatusCode status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE + problemType(status)));
        problem.setTitle(statusTitle(status));

        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private String problemType(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "bad-request";
            case 401 -> "unauthorized";
            case 403 -> "forbidden";
            case 404 -> "not-found";
            case 500 -> "internal-server-error";
            default -> "request-failed";
        };
    }

    private String statusTitle(HttpStatusCode status) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        return resolved == null ? "Request Failed" : resolved.getReasonPhrase();
    }
}