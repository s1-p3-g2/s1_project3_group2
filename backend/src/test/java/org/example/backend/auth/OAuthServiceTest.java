package org.example.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import java.util.List;
import org.example.backend.users.User;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description: Tests provider code exchange, email verification, and failure handling.
 *
 * @since 12/4/2026
 */
class OAuthServiceTest {

  private static final String REDIRECT_URI = "http://localhost:8081/auth";
  private static final String VERIFIER = "a".repeat(43);
  private static final String GITHUB_TOKEN_URL =
      "https://github.com/login/oauth/access_token";
  private static final String GOOGLE_TOKEN_URL =
      "https://oauth2.googleapis.com/token";
  private static final String AUTHORIZATION_CODE = "test-code";

  private UserService userService;
  private JwtTokenService jwtTokenService;
  private MockRestServiceServer server;
  private OAuthService service;

  @BeforeEach
  void setUp() {
    userService = mock(UserService.class);
    jwtTokenService = mock(JwtTokenService.class);

    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();

    service = new OAuthService(
        userService,
        jwtTokenService,
        builder,
        "github-client",
        "github-secret",
        List.of(REDIRECT_URI),
        "google-client",
        "google-secret",
        List.of(REDIRECT_URI));
  }

  @AfterEach
  void verifyProviderRequests() {
    server.verify();
  }

  @Test
  void githubExchangeSendsPkceAndReturnsAppJwt() {
    expectGithubToken();
    expectGithubProfile();
    expectGithubEmails("""
        [
          {
            "email": "unverified@example.test",
            "primary": false,
            "verified": false
          },
          {
            "email": "duck@example.test",
            "primary": true,
            "verified": true
          }
        ]
        """);

    User user = mock(User.class);
    when(user.getUserId()).thenReturn(42L);
    when(userService.findOrCreateUser(
        "github", "987", "Duck42", "https://example.test/avatar.png",
        "duck@example.test")).thenReturn(user);
    when(jwtTokenService.issueToken(42L)).thenReturn("app-jwt");

    String result = service.exchangeGithub(request());

    assertEquals("app-jwt", result);
    verify(userService).findOrCreateUser(
        "github", "987", "Duck42", "https://example.test/avatar.png",
        "duck@example.test");
    verify(jwtTokenService).issueToken(42L);
  }

  @Test
  void githubRejectsUnverifiedPrimaryEmail() {
    expectGithubToken();
    expectGithubProfile();
    expectGithubEmails("""
        [
          {
            "email": "duck@example.test",
            "primary": true,
            "verified": false
          }
        ]
        """);

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request()));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void githubRejectsEmptyEmailList() {
    expectGithubToken();
    expectGithubProfile();
    expectGithubEmails("[]");

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request()));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void githubRejectsUnknownRedirectBeforeContactingProvider() {
    var request = new OAuthCodeRequest(
        AUTHORIZATION_CODE, VERIFIER, "https://other.example/auth");

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void githubRejectsProviderErrorReturnedWithHttp200() {
    server.expect(requestTo(GITHUB_TOKEN_URL))
        .andRespond(withSuccess(
            "{\"error\":\"bad_verification_code\"}",
            MediaType.APPLICATION_JSON));

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request()));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void providerOutageReturns502WithoutIssuingJwt() {
    server.expect(requestTo(GITHUB_TOKEN_URL))
        .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request()));

    assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void githubRejectsMissingAccessToken() {
    server.expect(requestTo(GITHUB_TOKEN_URL))
        .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request()));

    assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void emailConflictDoesNotIssueJwt() {
    expectGithubToken();
    expectGithubProfile();
    expectGithubEmails("""
        [
          {
            "email": "duck@example.test",
            "primary": true,
            "verified": true
          }
        ]
        """);

    var conflict = new ResponseStatusException(
        HttpStatus.CONFLICT,
        "This email is already registered with a different sign-in provider");

    when(userService.findOrCreateUser(
        "github", "987", "Duck42", "https://example.test/avatar.png",
        "duck@example.test")).thenThrow(conflict);

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGithub(request()));

    assertSame(conflict, exception);
    verifyNoInteractions(jwtTokenService);
  }

  @Test
  void googleRejectsUnknownRedirectBeforeContactingProvider() {
    var request = new OAuthCodeRequest(
        AUTHORIZATION_CODE, VERIFIER, "https://other.example/auth");

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGoogle(request));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void googleRejectedCodeReturns401() {
    server.expect(requestTo(GOOGLE_TOKEN_URL))
        .andRespond(withStatus(HttpStatus.BAD_REQUEST)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"error\":\"invalid_grant\"}"));

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGoogle(request()));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  @Test
  void googleRejectsMissingIdToken() {
    server.expect(requestTo(GOOGLE_TOKEN_URL))
        .andRespond(withSuccess(
            "{\"access_token\":\"google-provider-token\"}",
            MediaType.APPLICATION_JSON));

    ResponseStatusException exception = assertThrows(
        ResponseStatusException.class,
        () -> service.exchangeGoogle(request()));

    assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    verifyNoInteractions(userService, jwtTokenService);
  }

  private OAuthCodeRequest request() {
    return new OAuthCodeRequest(AUTHORIZATION_CODE, VERIFIER, REDIRECT_URI);
  }

  private void expectGithubToken() {
    var expectedForm = new LinkedMultiValueMap<String, String>();
    expectedForm.add("grant_type", "authorization_code");
    expectedForm.add("client_id", "github-client");
    expectedForm.add("client_secret", "github-secret");
    expectedForm.add("code", AUTHORIZATION_CODE);
    expectedForm.add("code_verifier", VERIFIER);
    expectedForm.add("redirect_uri", REDIRECT_URI);

    server.expect(requestTo(GITHUB_TOKEN_URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentType(MediaType.APPLICATION_FORM_URLENCODED))
        .andExpect(content().formData(expectedForm))
        .andRespond(withSuccess(
            "{\"access_token\":\"github-provider-token\"}",
            MediaType.APPLICATION_JSON));
  }

  private void expectGithubProfile() {
    server.expect(requestTo("https://api.github.com/user"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header(
            HttpHeaders.AUTHORIZATION, "Bearer github-provider-token"))
        .andRespond(withSuccess("""
            {
              "id": 987,
              "login": "Duck42",
              "avatar_url": "https://example.test/avatar.png"
            }
            """, MediaType.APPLICATION_JSON));
  }

  private void expectGithubEmails(String response) {
    server.expect(requestTo("https://api.github.com/user/emails?per_page=100"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header(
            HttpHeaders.AUTHORIZATION, "Bearer github-provider-token"))
        .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));
  }
}
