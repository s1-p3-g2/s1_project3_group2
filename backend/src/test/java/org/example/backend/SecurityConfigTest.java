package org.example.backend;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.example.backend.users.UserService;
/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description:
 * @since 12/2/2026
 */

/** Tests bearer authentication on the current-user endpoint. */
@WebMvcTest(
    controllers = AuthCheckController.class,
    properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.issuer=rate-my-duck",
        "app.jwt.audience=rate-my-duck-api",
        "app.jwt.ttl=15m"
    })
@Import({SecurityConfig.class, JwtTokenService.class})
class SecurityConfigTest {

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private UserService userService;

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
}
