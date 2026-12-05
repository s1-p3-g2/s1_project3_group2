package org.example.backend;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import org.example.backend.auth.AuthCheckController;
import org.example.backend.auth.JwtTokenService;
import org.example.backend.users.User;
import org.example.backend.users.UserRepository;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests bearer authentication on the current-user endpoint.
 *
 * @author Victoria Ha
 * @version 0.1.1
 * @since 12/3/2026
 */
@WebMvcTest(
    controllers = AuthCheckController.class,
    properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.issuer=rate-my-duck",
        "app.jwt.audience=rate-my-duck-api",
        "app.jwt.ttl=15m"
    })
@Import({SecurityConfig.class, JwtTokenService.class, UserService.class})
class SecurityConfigTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JwtTokenService jwtTokenService;

  @MockitoBean
  private UserRepository userRepository;

  @MockitoBean
  private ClientRegistrationRepository clientRegistrationRepository;

  @MockitoBean
  private OAuth2AuthorizedClientService authorizedClientService;

  @Test
  void invalidBearerTokenReturns401AndBearerChallenge() throws Exception {
    mockMvc.perform(get("/api/me")
            .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
        .andExpect(header().doesNotExist(HttpHeaders.LOCATION));
  }

  @Test
  void validBearerTokenReturnsStoredUserWithoutSessionCookie() throws Exception {
    User storedUser = mock(User.class);
    when(storedUser.getUserId()).thenReturn(42L);
    when(storedUser.getUsername()).thenReturn("Duck42");
    when(storedUser.getProvider()).thenReturn("github");
    when(storedUser.getAuthSub()).thenReturn("github-987");
    when(storedUser.getEmail()).thenReturn("duck42@example.test");
    when(storedUser.isAdmin()).thenReturn(true);
    when(userRepository.findById(42L)).thenReturn(Optional.of(storedUser));

    String token = jwtTokenService.issueToken(42L);

    mockMvc.perform(get("/api/me")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.authenticated").value(true))
        .andExpect(jsonPath("$.userId").value(42))
        .andExpect(jsonPath("$.username").value("Duck42"))
        .andExpect(jsonPath("$.provider").value("github"))
        .andExpect(jsonPath("$.providerUserId").value("github-987"))
        .andExpect(jsonPath("$.email").value("duck42@example.test"))
        .andExpect(jsonPath("$.isAdmin").value(true));

    verify(userRepository).findById(42L);
  }

  @Test
  void logoutFromExpoInvalidatesSessionAndClearsSessionCookie() throws Exception {
    var session = new MockHttpSession();
    session.setAttribute("pendingAccessToken", "test-token");

    mockMvc.perform(post("/api/auth/logout")
            .servletPath("/api/auth/logout")
            .header(HttpHeaders.ORIGIN, "http://localhost:8081")
            .session(session))
        .andExpect(status().isNoContent())
        .andExpect(cookie().maxAge("JSESSIONID", 0))
        .andExpect(header().doesNotExist(HttpHeaders.LOCATION));

    assertTrue(session.isInvalid());
  }

  @Test
  void logoutFromAnotherOriginIsRejectedAndPreservesSession() throws Exception {
    var session = new MockHttpSession();
    session.setAttribute("pendingAccessToken", "test-token");

    mockMvc.perform(post("/api/auth/logout")
            .servletPath("/api/auth/logout")
            .header(HttpHeaders.ORIGIN, "https://other.example")
            .session(session))
        .andExpect(status().isForbidden());

    assertFalse(session.isInvalid());
    assertEquals("test-token", session.getAttribute("pendingAccessToken"));
  }
}