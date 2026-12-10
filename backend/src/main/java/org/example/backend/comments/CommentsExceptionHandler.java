package org.example.backend.comments;

import java.net.URI;
import org.example.backend.comments.controller.CommentsController;
import org.example.backend.comments.service.CommentForbiddenException;
import org.example.backend.comments.service.CommentNotFoundException;
import org.example.backend.comments.service.InvalidCommentException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = CommentsController.class)
public class CommentsExceptionHandler {

    private static final String PROBLEM_BASE = "urn:ratemyduck:problem:comment-";

    @ExceptionHandler({
            InvalidCommentException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(Exception exception) {
        String detail = exception instanceof InvalidCommentException
                ? exception.getMessage()
                : "The comment request is malformed or invalid.";
        return problem(HttpStatus.BAD_REQUEST, detail);
    }

    @ExceptionHandler(CommentNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(CommentNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(CommentForbiddenException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(CommentForbiddenException exception) {
        return problem(HttpStatus.FORBIDDEN, exception.getMessage());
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

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDatabaseError(DataAccessException exception) {
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "The comment could not be processed.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedError(Exception exception) {
        return problem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred while processing the comment request.");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatusCode status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE + problemType(status)));
        HttpStatus resolved = HttpStatus.resolve(status.value());
        problem.setTitle(resolved == null ? "Request Failed" : resolved.getReasonPhrase());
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
            case 500 -> "internal-server-error";
            default -> "request-failed";
        };
    }
}
