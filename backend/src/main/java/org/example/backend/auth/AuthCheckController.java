package org.example.backend.auth;

import java.util.LinkedHashMap;
import java.util.Map;
import org.example.backend.users.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Returns the authenticated user's stored account information.
 *
 * @author Victoria Ha
 * @version 0.2.0
 * @since 12/4/2026
 */
@RestController
public class AuthCheckController {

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
   * Returns the authenticated user's identity, profile information, and email.
   *
   * @param authentication the authentication established by Spring Security
   * @return the authenticated user's stored information
   */
  @GetMapping("/api/me")
  public Map<String, Object> me(Authentication authentication) {
    var user = userService.requireUser(authentication);

    Map<String, Object> response = new LinkedHashMap<>();
    response.put("userId", user.getUserId());
    response.put("username", user.getUsername());
    response.put("bio", user.getBio());
    response.put("profilePic", user.getProfilePic());
    response.put("authenticated", true);
    response.put("provider", user.getProvider());
    response.put("providerUserId", user.getAuthSub());
    response.put("isAdmin", user.isAdmin());
    response.put("email", user.getEmail());

    return response;
  }
}