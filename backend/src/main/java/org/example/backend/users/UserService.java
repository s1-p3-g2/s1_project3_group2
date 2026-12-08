package org.example.backend.users;

import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Manages user lookup, OAuth provisioning, and administrator permissions.
 *
 * <p>Description: God(me, the author) hates me(the users) and everything I stand for(api
 * routes involving them) also this decides what happens with the data from the User Repo.
 * 12/3 - adds protections for promote because demoting requires an email but promotion doesn't. thats a problem.
 *12/4 - missing auth or unsuppoorted auth returns 401, jwt sub has userID, Spring signs
 *
 * @author Victoria Ha
 * @version 0.1.4
 * @since 12/3/2026
 */
@Service
public class UserService {

  private final UserRepository userRepository;
  private static final int MAX_USERNAME_LENGTH = 100;
  private static final int MAX_PROFILE_PIC_URL_LENGTH = 500;

  /**
   * Creates the service with the user repository.
   *
   * @param userRepository the repository used to access stored users
   */
  public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  /**
   * Finds a user by database ID.
   *
   * @param userId the database user ID
   * @return the matching database user
   * @throws ResponseStatusException if no matching user exists
   */
  public User findUser(Long userId) {
    return userRepository
        .findById(userId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
  }

  /**
   * Returns the existing app user, or creates one on their first login.
   *  * Identity and profile values must come from a verified provider identity.
   * Existing profiles and administrator permissions are preserved.
   * Rejects emails already associated with a different OAuth provider.
   *
   * @param provider the OAuth provider
   * @param providerUserId the provider-specific user ID
   * @param username the initial display name
   * @param profilePic the initial profile picture link
   * @param email the verified email supplied by the provider
   * @return the existing or newly saved user
   * @throws ResponseStatusException if the email is missing or belongs to another provider
   */
  @Transactional
  public User findOrCreateUser(
      String provider,
      String providerUserId,
      String username,
      String profilePic,
      String email) {
    if (email == null || email.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "An email address is required to sign in");
    }

    String trimmedEmail = email.strip();

    if (userRepository.existsByEmailIgnoreCaseAndProviderNot(trimmedEmail, provider)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "This email is already registered with a different sign-in provider");
    }

    return userRepository
        .findByProviderAndAuthSub(provider, providerUserId)
        .orElseGet(
            () -> {
              User newUser =
                  new User(username, provider, providerUserId, null, profilePic, trimmedEmail);

              return userRepository.save(newUser);
            });
  }

  /**
   * Checks the stored administrator status for a user.
   *
   * @param userId the database user ID
   * @return true if the user exists and has administrator access
   */
  public boolean isAdmin(Long userId) {
    return userRepository
        .findById(userId)
        .map(User::isAdmin)
        .orElse(false);
  }

  /**
   * Requires the current user to have administrator access.
   *
   * @param authentication the current request's authentication
   * @throws ResponseStatusException if the caller lacks an app account or administrator access,
   *                                 or is not authenticated
   */
  public void requireAdmin(Authentication authentication) {
    User currentUser = requireUser(authentication);

    if (!currentUser.isAdmin()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Administrator access is required");
    }
  }
  /**
   * Updates the signed-in user's editable profile fields.
   *
   * @param authentication the current request's authentication
   * @param username the requested display name
   * @param bio the requested biography
   * @param profilePic the requested profile photo URL
   */
  @Transactional
  public void updateProfile(
      Authentication authentication,
      String username,
      String bio,
      String profilePic) {

    if (username == null || username.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Display name cannot be blank");
    }

    String trimmedUsername = username.strip();

    if (trimmedUsername.length() > MAX_USERNAME_LENGTH) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Display name cannot exceed 100 characters");
    }

    String trimmedBio =
        bio == null || bio.isBlank()
            ? null
            : bio.strip();

    if (trimmedBio != null && trimmedBio.length() > 250) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Bio cannot exceed 250 characters");
    }

    String normalizedProfilePic = normalizeProfilePictureUrl(profilePic);

    User currentUser = requireUser(authentication);
    currentUser.setUsername(trimmedUsername);
    currentUser.setBio(trimmedBio);
    currentUser.setProfilePic(normalizedProfilePic);

    userRepository.save(currentUser);
  }

  /**
   * Validates and normalizes a user-provided profile picture URL.
   *
   * @param profilePic the requested profile picture URL
   * @return the validated URL, or null when no photo is requested
   */
  private String normalizeProfilePictureUrl(String profilePic) {
    if (profilePic == null || profilePic.isBlank()) {
      return null;
    }

    String trimmedProfilePic = profilePic.strip();

    if (trimmedProfilePic.length() > MAX_PROFILE_PIC_URL_LENGTH) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Profile photo URL is too long");
    }

    try {
      URI uri = URI.create(trimmedProfilePic);

      boolean isHttps = "https".equalsIgnoreCase(uri.getScheme());
      boolean hasHost = uri.getHost() != null;
      boolean hasCredentials = uri.getUserInfo() != null;

      if (!isHttps || !hasHost || hasCredentials) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Profile photo URL must be a valid HTTPS URL");
      }

      return trimmedProfilePic;
    } catch (IllegalArgumentException exception) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Profile photo URL must be valid");
    }
  }

  /**
   * Changes a target user's administrator status after checking the caller's permissions.
   *
   * @param authentication the current request's authentication
   * @param targetUserId the database ID of the user to update
   * @param admin whether the target should have administrator access
   * @throws ResponseStatusException if the caller is not authorized or the target does not exist
   *                                 or has no stored email address
   */
  @Transactional
  public void changeAdminStatus(
      Authentication authentication, Long targetUserId, boolean admin) {
    requireAdmin(authentication);

    User targetUser = findUser(targetUserId);
    String email = targetUser.getEmail();
    if (email == null || email.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "The target user needs an email before their role can change");
    }

    targetUser.setAdmin(admin);
    userRepository.save(targetUser);
  }

  /**
   * Lists stored user profiles for an administrator.
   *
   * @param authentication the current request's authentication
   * @return the stored user profiles
   * @throws ResponseStatusException if the caller is not authorized
   */
  @Transactional(readOnly = true)
  public List<UserResponse> getUsers(Authentication authentication) {
    requireAdmin(authentication);

    return userRepository.findAll().stream()
        .map(
            user ->
                new UserResponse(
                    user.getUserId(),
                    user.getUsername(),
                    user.getBio(),
                    user.getProfilePic(),
                    user.isAdmin(),
                    user.getEmail()))
        .toList();
  }

  /**
   * Looks up the database user identified by the application's JWT.
   *
   * @param authentication the current request's authentication
   * @return the matching database user
   * @throws ResponseStatusException if authentication is invalid or the user is missing
   */
  @Transactional(readOnly = true)
  public User requireUser(Authentication authentication) {
    if (!(authentication instanceof JwtAuthenticationToken jwt)
        || !jwt.isAuthenticated()) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Sign-in is required");
    }

    String subject = jwt.getToken().getSubject();
    long userId;

    try {
      userId = Long.parseLong(subject);
    } catch (NumberFormatException exception) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Invalid user ID in access token");
    }

    if (userId <= 0) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Invalid user ID in access token");
    }

    return findUser(userId);
  }

  /**
   * Contains the user profile information returned by the service.
   *
   * @param userId the database user ID
   * @param username the display name
   * @param bio the profile biography
   * @param profilePic the profile picture link
   * @param isAdmin whether the user has administrator access
   * @param email the stored email address
   */
  public record UserResponse(
      Long userId,
      String username,
      String bio,
      String profilePic,
      boolean isAdmin,
      String email) {
  }
}