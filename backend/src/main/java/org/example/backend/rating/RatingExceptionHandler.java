package org.example.backend.rating;

import java.net.URI;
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
 * RFC 9457 error responses for rating endpoints only.
 *
 * <p>The advice is scoped to {@link RatingController}, so unrelated API areas retain their
 * existing response behavior until they are migrated separately.
 */
@RestControllerAdvice(assignableTypes = RatingController.class)
public class RatingExceptionHandler {

  private static final String PROBLEM_BASE = "urn:ratemyduck:problem:rating-";

  /** Converts a rating service status exception to an RFC 9457 response. */
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException exception) {
    HttpStatusCode status = exception.getStatusCode();
    String detail = exception.getReason();
    if (detail == null || detail.isBlank()) {
      detail = status.toString();
    }

    return problem(status, detail);
  }

  /** Converts malformed or otherwise invalid rating requests to an RFC 9457 response. */
  @ExceptionHandler({
      HttpMessageNotReadableException.class,
      MethodArgumentTypeMismatchException.class,
      IllegalArgumentException.class
  })
  public ResponseEntity<ProblemDetail> handleBadRequest(Exception exception) {
    String detail = exception instanceof HttpMessageNotReadableException
        ? "The rating request body is malformed or missing."
        : "The rating request is invalid.";
    return problem(HttpStatus.BAD_REQUEST, detail);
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
      default -> "request-failed";
    };
  }

  private String statusTitle(HttpStatusCode status) {
    HttpStatus resolved = HttpStatus.resolve(status.value());
    return resolved == null ? "Request Failed" : resolved.getReasonPhrase();
  }
}
