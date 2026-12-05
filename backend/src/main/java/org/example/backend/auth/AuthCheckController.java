package org.example.backend.auth;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.example.backend.users.UserService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Returns the current user's authentication status and stored account information.
 *
 * <p>Description: authController uwu now manages sessioning and checks
 * whether idenetities have db admin access or not
 * changed upon implementing the 409 rejection
 *
 * @author Victoria Ha
 * @version 0.1.3
 * @since 12/3/2026
 */
@RestController
public class AuthCheckController {

  private static final String EXPO_WEB_ORIGIN = "http://localhost:8081";
  private static final String PENDING_TOKEN = "pendingAccessToken";

  private final Object tokenCollectionLock = new Object();
  private final UserService userService;

  /**
   * Creates the controller with the user lookup service.
   *
   * @param userService the service used to retrieve the authenticated user
   */
  public AuthCheckController(UserService userService) {
    this.userService = userService;
  }

  /**
   * Returns the authenticated user's provider identity, admin status, and email.
   *
   * @param authentication the current request's authentication
   * @return the authentication status and stored user information
   */
  // adds stored email
  // TODO: Verify /api/me returns the stored email once Supabase is resumed.
  @GetMapping("/api/me")
  public Map<String, Object> me(Authentication authentication) {
    var user = userService.requireUser(authentication);

    return Map.of(
        "userId", user.getUserId(),
        "username", user.getUsername(),
        "authenticated", true,
        "provider", user.getProvider(),
        "providerUserId", user.getAuthSub(),
        "isAdmin", user.isAdmin(),
        "email", user.getEmail());
  }

  /**
   * Collects the access token saved during a successful OAuth login.
   *
   * @param request the browser request carrying the session cookie
   * @param authentication the signed-in OAuth user
   * @return the pending token, or an error if it cannot be collected
   */
  @PostMapping("/api/auth/token")
  public ResponseEntity<Map<String, String>> collectToken(
      HttpServletRequest request, Authentication authentication) {
    if (!EXPO_WEB_ORIGIN.equals(request.getHeader("Origin"))) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .cacheControl(CacheControl.noStore())
          .body(Map.of("message", "Token collection requires the Expo Web origin."));
    }

    var session = request.getSession(false);
    if (session == null
        || !(authentication instanceof OAuth2AuthenticationToken oauth)
        || !oauth.isAuthenticated()) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .cacheControl(CacheControl.noStore())
          .body(Map.of("message", "OAuth sign-in is required."));
    }

    synchronized (tokenCollectionLock) {
      if (!(session.getAttribute(PENDING_TOKEN) instanceof String accessToken)) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .cacheControl(CacheControl.noStore())
            .body(Map.of("message", "No access token is pending. Sign in again."));
      }

      session.removeAttribute(PENDING_TOKEN);
      return ResponseEntity.ok()
          .cacheControl(CacheControl.noStore())
          .body(Map.of("access_token", accessToken, "token_type", "Bearer"));
    }
  }
}