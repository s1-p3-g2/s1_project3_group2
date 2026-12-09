package org.example.backend.duck;

import java.net.URI;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/**
 * RFC 9457 error responses for duck endpoints only.
 *
 * <p>The advice is scoped to {@link DuckController}, so unrelated API areas retain their
 * existing response behavior until they are migrated separately.
 */
@RestControllerAdvice(assignableTypes = DuckController.class)
public class DuckExceptionHandler {

    private static final String PROBLEM_BASE = "urn:ratemyduck:problem:duck-";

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

    @ExceptionHandler(EmptyResultDataAccessException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(EmptyResultDataAccessException exception) {
        return problem(HttpStatus.NOT_FOUND, "No duck exists with the requested duck_id.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDatabaseError(DataAccessException exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "The duck could not be processed.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        String detail = exception.getReason();
        if (detail == null || detail.isBlank()) {
            detail = status.toString();
        }
        return problem(status, detail);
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
            case 409 -> "conflict";
            case 500 -> "http-internal-server-error";
            default -> "request-failed";
        };
    }

    private String statusTitle(HttpStatusCode status) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        return resolved == null ? "Request Failed" : resolved.getReasonPhrase();
    }
}
