package org.example.backend.auth;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description: formats error messages within the authController. IT DOES NOT FORMAT PRE-CONTROLLER 401'S
 * @since 12/9/2026
 */

/**
 * RFC 9457 error responses for login and current-user endpoints.
 */
@RestControllerAdvice(assignableTypes = {
    AuthController.class,
    AuthCheckController.class
})
public class AuthExceptionHandler {

  private static final String PROBLEM_BASE = "urn:ratemyduck:problem:auth-";

  /** Converts errors raised by the authentication and user services. */
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ProblemDetail> handleResponseStatus(
      ResponseStatusException exception) {

    HttpStatusCode status = exception.getStatusCode();
    String detail = exception.getReason();

    if (detail == null || detail.isBlank()) {
      detail = status.toString();
    }

    return problem(status, detail);
  }

  /** Handles invalid fields in an OAuth code exchange request. */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleValidation(
      MethodArgumentNotValidException exception) {

    String detail = exception.getBindingResult().getFieldErrors().stream()
        .findFirst()
        .map(error -> error.getDefaultMessage())
        .orElse("The authentication request is invalid.");

    return problem(HttpStatus.BAD_REQUEST, detail);
  }

  /** Handles missing or malformed JSON request bodies. */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleUnreadableBody(
      HttpMessageNotReadableException exception) {

    return problem(
        HttpStatus.BAD_REQUEST,
        "The authentication request body is malformed or missing.");
  }

  private ResponseEntity<ProblemDetail> problem(
      HttpStatusCode status, String detail) {

    ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
    body.setType(URI.create(PROBLEM_BASE + problemType(status)));
    body.setTitle(statusTitle(status));

    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(body);
  }

  private String problemType(HttpStatusCode status) {
    return switch (status.value()) {
      case 400 -> "bad-request";
      case 401 -> "unauthorized";
      case 403 -> "forbidden";
      case 404 -> "not-found";
      case 409 -> "conflict";
      case 502 -> "provider-failed";
      default -> "request-failed";
    };
  }

  private String statusTitle(HttpStatusCode status) {
    HttpStatus resolved = HttpStatus.resolve(status.value());
    return resolved == null ? "Request Failed" : resolved.getReasonPhrase();
  }
}