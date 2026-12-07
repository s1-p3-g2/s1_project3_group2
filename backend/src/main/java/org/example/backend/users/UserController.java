package org.example.backend.users;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Provides user profile and administrator routes.
 *
 * @author Victoria Ha
 * @version 0.2.0
 * @since 11/27/2026
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

  private final UserService userService;

  /**
   * Creates the controller with the user management service.
   *
   * @param userService the service that enforces permissions and manages users
   */
  public UserController(UserService userService) {
    this.userService = userService;
  }

  /**
   * Lists users after checking the caller's administrator permissions.
   *
   * @param authentication the current request's authentication
   * @return the stored user profiles
   */
  @GetMapping
  public List<UserService.UserResponse> getUsers(Authentication authentication) {
    return userService.getUsers(authentication);
  }

  /**
   * Contains editable profile information.
   *
   * @param username the requested display name
   * @param bio the requested biography
   * @param profilePic the requested profile photo URL
   */
  public record ProfileUpdateRequest(
      String username,
      String bio,
      String profilePic) {
  }

  /**
   * Updates the signed-in user's editable profile fields.
   *
   * @param authentication the current request's authentication
   * @param request the requested profile changes
   */
  @PatchMapping("/me")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void updateProfile(
      Authentication authentication,
      @RequestBody ProfileUpdateRequest request) {

    if (request == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Profile request is required");
    }

    userService.updateProfile(
        authentication,
        request.username(),
        request.bio(),
        request.profilePic());
  }

  /**
   * Contains the requested administrator status.
   *
   * @param isAdmin whether the target user should have administrator access
   */
  public record AdminStatusRequest(Boolean isAdmin) {
  }

  /**
   * Changes the target user's administrator status after checking permissions.
   *
   * @param authentication the current request's authentication
   * @param userId the database ID of the target user
   * @param request the requested administrator status
   */
  @PatchMapping("/{userId}/admin")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changeAdminStatus(
      Authentication authentication,
      @PathVariable("userId") Long userId,
      @RequestBody AdminStatusRequest request) {

    if (request.isAdmin() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "isAdmin is required");
    }

    userService.changeAdminStatus(authentication, userId, request.isAdmin());
  }
}