package org.example.backend;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import org.example.backend.auth.AuthCheckController;
import org.example.backend.auth.AuthController;
import org.example.backend.auth.JwtTokenService;
import org.example.backend.auth.OAuthCodeRequest;
import org.example.backend.auth.OAuthService;
import org.example.backend.users.User;
import org.example.backend.users.UserRepository;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests stateless bearer authentication and access to OAuth exchange routes.
 *
 * @author Victoria Ha
 * @version 0.2.0
 * @since 12/3/2026
 */
@WebMvcTest(
    controllers = {AuthCheckController.class, AuthController.class},
    properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.issuer=rate-my-duck",
        "app.jwt.audience=rate-my-duck-api",
        "app.jwt.ttl=15m"
    })
@Import({SecurityConfig.class, JwtTokenService.class, UserService.class})
class SecurityConfigTest {

  private static final String CODE_VERIFIER = "a".repeat(43);
  private static final String REDIRECT_URI = "http://localhost:8081/auth";
  private static final String CURRENT_USER_ENDPOINT = "/api/me";
  private static final String BEARER_TOKEN_TYPE = "Bearer";

  private static final String VALID_REQUEST = """
      {
        "code": "test-code",
        "codeVerifier": "%s",
        "redirectUri": "%s"
      }
      """.formatted(CODE_VERIFIER, REDIRECT_URI);

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JwtTokenService jwtTokenService;

  @MockitoBean
  private UserRepository userRepository;

  @MockitoBean
  private OAuthService oauthService;

  @Test
  void missingBearerTokenReturns401WithoutRedirectOrSession() throws Exception {
    mockMvc.perform(get("/api/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(
            HttpHeaders.WWW_AUTHENTICATE, startsWith(BEARER_TOKEN_TYPE)))
        .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(result ->
            assertNull(result.getRequest().getSession(false)));

    verifyNoInteractions(userRepository);
  }

  @Test
  void invalidBearerTokenReturns401AndBearerChallenge() throws Exception {
    mockMvc.perform(get(CURRENT_USER_ENDPOINT)
            .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(
            HttpHeaders.WWW_AUTHENTICATE, startsWith(BEARER_TOKEN_TYPE)))
        .andExpect(header().doesNotExist(HttpHeaders.LOCATION));

    verifyNoInteractions(userRepository);
  }

  @Test
  void validBearerTokenReturnsStoredUserWithoutCreatingSession() throws Exception {
    User storedUser = mock(User.class);
    when(storedUser.getUserId()).thenReturn(42L);
    when(storedUser.getUsername()).thenReturn("Duck42");
    when(storedUser.getProvider()).thenReturn("github");
    when(storedUser.getAuthSub()).thenReturn("github-987");
    when(storedUser.getEmail()).thenReturn("duck42@example.test");
    when(storedUser.isAdmin()).thenReturn(true);
    when(userRepository.findById(42L)).thenReturn(Optional.of(storedUser));

    String token = jwtTokenService.issueToken(42L);

    mockMvc.perform(get(CURRENT_USER_ENDPOINT)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.authenticated").value(true))
        .andExpect(jsonPath("$.userId").value(42))
        .andExpect(jsonPath("$.username").value("Duck42"))
        .andExpect(jsonPath("$.provider").value("github"))
        .andExpect(jsonPath("$.providerUserId").value("github-987"))
        .andExpect(jsonPath("$.email").value("duck42@example.test"))
        .andExpect(jsonPath("$.isAdmin").value(true))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(result ->
            assertNull(result.getRequest().getSession(false)));

    verify(userRepository).findById(42L);
  }

  @Test
  void sessionIdentityCannotAuthenticateApiRequest() throws Exception {
    var authentication = UsernamePasswordAuthenticationToken.authenticated(
        "session-user", null, List.of());
    var context = new SecurityContextImpl(authentication);
    var session = new MockHttpSession();

    session.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        context);

    mockMvc.perform(get(CURRENT_USER_ENDPOINT).session(session))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(
            HttpHeaders.WWW_AUTHENTICATE, startsWith(BEARER_TOKEN_TYPE)))
        .andExpect(header().doesNotExist(HttpHeaders.LOCATION));

    verifyNoInteractions(userRepository);
  }

  @Test
  void githubExchangeIsAccessibleWithoutBearerToken() throws Exception {
    var request = new OAuthCodeRequest(
        "test-code", CODE_VERIFIER, REDIRECT_URI);
    when(oauthService.exchangeGithub(request)).thenReturn("github-app-jwt");

    mockMvc.perform(post("/auth/github")
            .contentType(MediaType.APPLICATION_JSON)
            .content(VALID_REQUEST))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.access_token").value("github-app-jwt"))
        .andExpect(jsonPath("$.token_type").value(BEARER_TOKEN_TYPE))
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(result ->
            assertNull(result.getRequest().getSession(false)));

    verify(oauthService).exchangeGithub(request);
  }

  @Test
  void googleExchangeIsAccessibleWithoutBearerToken() throws Exception {
    var request = new OAuthCodeRequest(
        "test-code", CODE_VERIFIER, REDIRECT_URI);
    when(oauthService.exchangeGoogle(request)).thenReturn("google-app-jwt");

    mockMvc.perform(post("/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content(VALID_REQUEST))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.access_token").value("google-app-jwt"))
        .andExpect(jsonPath("$.token_type").value(BEARER_TOKEN_TYPE))
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(result ->
            assertNull(result.getRequest().getSession(false)));

    verify(oauthService).exchangeGoogle(request);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/auth/github", "/auth/google"})
  void missingExchangeFieldsReturn400(String endpoint) throws Exception {
    mockMvc.perform(post(endpoint)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(oauthService);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/auth/github", "/auth/google"})
  void malformedPkceVerifierReturns400(String endpoint) throws Exception {
    String body = """
        {
          "code": "test-code",
          "codeVerifier": "too-short",
          "redirectUri": "http://localhost:8081/auth"
        }
        """;

    mockMvc.perform(post(endpoint)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(oauthService);
  }
}
