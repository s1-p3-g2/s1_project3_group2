package org.example.backend.auth;


import org.example.backend.users.User;
import org.example.backend.users.UserRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// This is an E2E-only REST controller, not a JUnit test class.
@SuppressWarnings("PMD.TestClassWithoutTestCases")
@RestController
@Profile("e2e")
public class TestAuthController {
  private final UserRepository userRepository;
  private final JwtTokenService tokens;

  public TestAuthController(UserRepository userRepository, JwtTokenService tokens) {
    this.userRepository = userRepository;
    this.tokens = tokens;
  }

  @PostMapping("/test/token")
  AuthResponse tokenFor(@RequestParam String email) {
    User user = userRepository.findByEmail(email)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "E2E user not found"));

    return new AuthResponse(
        tokens.issueToken(user.getUserId()),
        "Bearer",
        user.getUserId()
    );
  }
}
