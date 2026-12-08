package org.example.backend.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exchanges provider authorization codes for application access tokens.
 *
 * @author Victoria Ha
 * @version 0.1.0
 * @since 12/4/2026
 */
@RestController
public class AuthController {

  private final OAuthService oauthService;

  /**
   * Creates the controller with the OAuth exchange service.
   *
   * @param oauthService the service handling provider authentication
   */
  public AuthController(OAuthService oauthService) {
    this.oauthService = oauthService;
  }

  /**
   * Authenticates through GitHub and returns an application JWT.
   *
   * @param request the authorization code and PKCE exchange details
   * @return the application access token
   */
  @PostMapping("/auth/github")
  public ResponseEntity<AuthResponse> github(
      @Valid @RequestBody OAuthCodeRequest request) {
    String token = oauthService.exchangeGithub(request);

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new AuthResponse(token, "Bearer"));
  }

  /**
   * Authenticates through Google and returns an application JWT.
   *
   * @param request the authorization code and PKCE exchange details
   * @return the application access token
   */
  @PostMapping("/auth/google")
  public ResponseEntity<AuthResponse> google(
      @RequestBody GoogleAuthRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google request is required");
    }

    String token;
    if (hasText(request.idToken())) {
      if (hasText(request.code())
          || hasText(request.codeVerifier())
          || hasText(request.redirectUri())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Send either a Google ID token or a web authorization code exchange");
      }

      token = oauthService.exchangeGoogleIdToken(request.idToken());
    } else {
      token = oauthService.exchangeGoogle(new OAuthCodeRequest(
          required(request.code(), "Authorization code is required"),
          requiredVerifier(request.codeVerifier()),
          required(request.redirectUri(), "Redirect URI is required")));
    }

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new AuthResponse(token, "Bearer"));
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }

  private static String required(String value, String message) {
    if (!hasText(value)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value;
  }

  private static String requiredVerifier(String value) {
    String verifier = required(value, "PKCE verifier is required");
    if (!Pattern.matches("[A-Za-z0-9._~-]{43,128}", verifier)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "PKCE verifier must contain 43–128 allowed characters");
    }
    return verifier;
  }

  /**
   * Application token returned after successful authentication.
   *
   * @param accessToken the application's signed JWT
   * @param tokenType the authorization scheme used for API requests
   */
  public record AuthResponse(
      @JsonProperty("access_token") String accessToken,
      @JsonProperty("token_type") String tokenType) {
  }

  /**
   * Request sent by either the web or Android Google client.
   *
   * @param code the web authorization code
   * @param codeVerifier the web PKCE verifier
   * @param redirectUri the web redirect URI
   * @param idToken the native Google identity token
   */
  public record GoogleAuthRequest(
      String code,
      String codeVerifier,
      String redirectUri,
      String idToken) {
  }
}
