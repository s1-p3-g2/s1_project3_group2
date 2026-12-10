package org.example.backend.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.backend.users.User;
import org.example.backend.users.UserRepository;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description: this disables securityfilters so it verifies controlled and service responses. and tests invalid URI's
 * @since 12/9/2026
 */

/**
 * Exercises authentication routes, validation, and stored user lookup.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class AuthIntegrationTest {

  private static final String VALID_VERIFIER = "a".repeat(43);

  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres =
      new PostgreSQLContainer("postgres:16-alpine");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserService userService;

  @Autowired
  private UserRepository userRepository;


  private long userId;

  @BeforeEach
  void setUp() {
    userRepository.deleteAll();

    User user = userService.findOrCreateUser(
        "github",
        "auth-integration-user",
        "Login Duck",
        "https://example.com/duck.png",
        "login@example.test");

    userId = user.getUserId();
  }

  @Test
  void meReturnsStoredUserProfile() throws Exception {
    mockMvc.perform(get("/api/me").principal(authentication(userId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value(userId))
        .andExpect(jsonPath("$.username").value("Login Duck"))
        .andExpect(jsonPath("$.provider").value("github"))
        .andExpect(jsonPath("$.providerUserId")
            .value("auth-integration-user"))
        .andExpect(jsonPath("$.email").value("login@example.test"))
        .andExpect(jsonPath("$.authenticated").value(true))
        .andExpect(jsonPath("$.isAdmin").value(false));
  }

  @Test
  void meWithoutAuthenticationReturnsRfc9457Unauthorized() throws Exception {
    mockMvc.perform(get("/api/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type")
            .value("urn:ratemyduck:problem:auth-unauthorized"))
        .andExpect(jsonPath("$.title").value("Unauthorized"))
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.detail").value("Sign-in is required"));
  }

  @Test
  void meWithMissingDatabaseUserReturnsRfc9457NotFound()
      throws Exception {

    mockMvc.perform(get("/api/me")
            .principal(authentication(userId + 999999)))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type")
            .value("urn:ratemyduck:problem:auth-not-found"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.detail").value("User not found"));
  }

  @Test
  void githubLoginRejectsMissingAuthorizationCode() throws Exception {
    mockMvc.perform(post("/auth/github")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "codeVerifier": "%s",
                  "redirectUri": "http://localhost:8081/auth"
                }
                """.formatted(VALID_VERIFIER)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type")
            .value("urn:ratemyduck:problem:auth-bad-request"))
        .andExpect(jsonPath("$.title").value("Bad Request"))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail")
            .value("Authorization code is required"));
  }

  @Test
  void googleLoginRejectsInvalidPkceVerifier() throws Exception {
    mockMvc.perform(post("/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "code": "test-code",
                  "codeVerifier": "short",
                  "redirectUri": "http://localhost:8081/auth"
                }
                """))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type")
            .value("urn:ratemyduck:problem:auth-bad-request"))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail")
            .value("PKCE verifier must contain 43–128 allowed characters"));
  }

  @Test
  void githubLoginRejectsDisallowedRedirectUri() throws Exception {
    mockMvc.perform(post("/auth/github")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "code": "test-code",
                  "codeVerifier": "%s",
                  "redirectUri": "https://unexpected.example/callback"
                }
                """.formatted(VALID_VERIFIER)))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type")
            .value("urn:ratemyduck:problem:auth-bad-request"))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail")
            .value("Redirect URI is not allowed"));
  }

  @Test
  void googleLoginRejectsMalformedJson() throws Exception {
    mockMvc.perform(post("/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type")
            .value("urn:ratemyduck:problem:auth-bad-request"))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.detail").value(
            "The authentication request body is malformed or missing."));
  }

  private JwtAuthenticationToken authentication(long id) {
    Jwt jwt = Jwt.withTokenValue("auth-integration-test-token")
        .header("alg", "HS256")
        .subject(Long.toString(id))
        .build();

    return new JwtAuthenticationToken(jwt, List.of());
  }
}
