package org.example.backend.auth;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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
      @Valid @RequestBody OAuthCodeRequest request) {
    String token = oauthService.exchangeGoogle(request);

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new AuthResponse(token, "Bearer"));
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
}