package org.example.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description: tests authentication routes, validation, user persistence, and JWT issuance.
 *      <p>Security filters are disabled for controller-level assertions. The successful
 *      GitHub test simulates provider responses without contacting GitHub.
 *
 * @since 12/9/2026
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class AuthIntegrationTest {

  private static final String VALID_VERIFIER = "a".repeat(43);
  private static final String TYPE_PATH = "$.type";
  private static final String STATUS_PATH = "$.status";
  private static final String DETAIL_PATH = "$.detail";
  private static final String BAD_REQUEST_TYPE =
      "urn:ratemyduck:problem:auth-bad-request";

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

  @Autowired
  private JwtTokenService jwtTokenService;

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
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:auth-unauthorized"))
        .andExpect(jsonPath("$.title").value("Unauthorized"))
        .andExpect(jsonPath(STATUS_PATH).value(401))
        .andExpect(jsonPath(DETAIL_PATH).value("Sign-in is required"));
  }

  @Test
  void meWithMissingDatabaseUserReturnsRfc9457NotFound()
      throws Exception {

    mockMvc.perform(get("/api/me")
            .principal(authentication(userId + 999999)))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:auth-not-found"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath(STATUS_PATH).value(404))
        .andExpect(jsonPath(DETAIL_PATH).value("User not found"));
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
        .andExpect(jsonPath(TYPE_PATH)
            .value(BAD_REQUEST_TYPE))
        .andExpect(jsonPath("$.title").value("Bad Request"))
        .andExpect(jsonPath(STATUS_PATH).value(400))
        .andExpect(jsonPath(DETAIL_PATH)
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
        .andExpect(jsonPath(TYPE_PATH)
            .value(BAD_REQUEST_TYPE))
        .andExpect(jsonPath(STATUS_PATH).value(400))
        .andExpect(jsonPath(DETAIL_PATH)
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
        .andExpect(jsonPath(TYPE_PATH)
            .value(BAD_REQUEST_TYPE))
        .andExpect(jsonPath(STATUS_PATH).value(400))
        .andExpect(jsonPath(DETAIL_PATH)
            .value("Redirect URI is not allowed"));
  }

  @Test
  void googleLoginRejectsMalformedJson() throws Exception {
    mockMvc.perform(post("/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value(BAD_REQUEST_TYPE))
        .andExpect(jsonPath(STATUS_PATH).value(400))
        .andExpect(jsonPath(DETAIL_PATH).value(
            "The authentication request body is malformed or missing."));
  }

  @Test
  void githubLoginWithAllowedRedirectCreatesUserAndReturnsAppJwt()
      throws Exception {

    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer github = MockRestServiceServer.bindTo(builder).build();

    OAuthService oauthService = new OAuthService(
        userService,
        jwtTokenService,
        builder,
        "test-github-client",
        "test-github-secret",
        List.of("http://localhost:8081/auth"),
        "test-google-client",
        "test-google-secret",
        List.of("http://localhost:8081/auth"));

    MockMvc loginMvc = MockMvcBuilders
        .standaloneSetup(new AuthController(oauthService))
        .setControllerAdvice(new AuthExceptionHandler())
        .build();

    var expectedForm = new LinkedMultiValueMap<String, String>();
    expectedForm.add("grant_type", "authorization_code");
    expectedForm.add("client_id", "test-github-client");
    expectedForm.add("client_secret", "test-github-secret");
    expectedForm.add("code", "valid-test-code");
    expectedForm.add("code_verifier", VALID_VERIFIER);
    expectedForm.add("redirect_uri", "http://localhost:8081/auth");

    github.expect(requestTo("https://github.com/login/oauth/access_token"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            org.springframework.test.web.client.match.MockRestRequestMatchers
                .content().formData(expectedForm))
        .andRespond(withSuccess(
            "{\"access_token\":\"github-test-token\"}",
            MediaType.APPLICATION_JSON));

    github.expect(requestTo("https://api.github.com/user"))
        .andRespond(withSuccess("""
            {
              "id": 987654,
              "login": "GitHub Duck",
              "avatar_url": "https://example.test/avatar.png"
            }
            """, MediaType.APPLICATION_JSON));

    github.expect(requestTo("https://api.github.com/user/emails?per_page=100"))
        .andRespond(withSuccess("""
            [
              {
                "email": "new-github-user@example.test",
                "primary": true,
                "verified": true
              }
            ]
            """, MediaType.APPLICATION_JSON));

    String response = loginMvc.perform(post("/auth/github")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "code": "valid-test-code",
                  "codeVerifier": "%s",
                  "redirectUri": "http://localhost:8081/auth"
                }
                """.formatted(VALID_VERIFIER)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token_type").value("Bearer"))
        .andExpect(jsonPath("$.access_token").isNotEmpty())
        .andReturn()
        .getResponse()
        .getContentAsString();

    github.verify();

    User saved = userRepository
        .findByProviderAndAuthSub("github", "987654")
        .orElseThrow();

    assertEquals("GitHub Duck", saved.getUsername());
    assertEquals("new-github-user@example.test", saved.getEmail());

    String token = JsonPath.read(response, "$.access_token");

    assertNotNull(token);
    assertEquals(
        Long.toString(saved.getUserId()),
        jwtTokenService.jwtDecoder().decode(token).getSubject());
  }

  private JwtAuthenticationToken authentication(long id) {
    Jwt jwt = Jwt.withTokenValue("auth-integration-test-token")
        .header("alg", "HS256")
        .subject(Long.toString(id))
        .build();

    return new JwtAuthenticationToken(jwt, List.of());
  }
}