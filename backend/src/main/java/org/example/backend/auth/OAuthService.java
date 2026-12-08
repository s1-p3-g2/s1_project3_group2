package org.example.backend.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.example.backend.users.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exchanges provider authorization codes and issues application access tokens.
 *
 * @author Victoria Ha
 * @version 0.1.0
 * Description: coordinates turning provider auth codes into an authenticated RMD login
 * @since 12/4/2026
 */
@Service
public class OAuthService {

  private static final int MAX_USERNAME_LENGTH = 100;

  private final UserService userService;
  private final JwtTokenService jwtTokenService;
  private final RestClient restClient;
  private final NimbusJwtDecoder googleDecoder;

  private final String githubClientId;
  private final String githubClientSecret;
  private final List<String> githubRedirectUris;

  private final String googleClientId;
  private final String googleClientSecret;
  private final List<String> googleRedirectUris;

  /**
   * Creates the exchange service using backend-only provider credentials.
   *
   * @param userService the application's user service
   * @param jwtTokenService the application's JWT issuer
   * @param restClientBuilder the HTTP client builder
   * @param githubClientId the GitHub application client ID
   * @param githubClientSecret the GitHub application secret
   * @param githubRedirectUris the allowed GitHub callback URIs
   * @param googleClientId the Google web client ID
   * @param googleClientSecret the Google web client secret
   * @param googleRedirectUris the allowed Google web callback URIs
   */
  public OAuthService(
      UserService userService,
      JwtTokenService jwtTokenService,
      RestClient.Builder restClientBuilder,
      @Value("${app.oauth.github.client-id}") String githubClientId,
      @Value("${app.oauth.github.client-secret}") String githubClientSecret,
      @Value("${app.oauth.github.allowed-redirect-uris}") List<String> githubRedirectUris,
      @Value("${app.oauth.google.client-id}") String googleClientId,
      @Value("${app.oauth.google.client-secret}") String googleClientSecret,
      @Value("${app.oauth.google.allowed-redirect-uris}") List<String> googleRedirectUris) {

    this.userService = userService;
    this.jwtTokenService = jwtTokenService;
    this.restClient = restClientBuilder.build();

    this.githubClientId = githubClientId;
    this.githubClientSecret = githubClientSecret;
    this.githubRedirectUris = List.copyOf(githubRedirectUris);

    this.googleClientId = googleClientId;
    this.googleClientSecret = googleClientSecret;
    this.googleRedirectUris = List.copyOf(googleRedirectUris);

    this.googleDecoder =
        NimbusJwtDecoder.withJwkSetUri(
                "https://www.googleapis.com/oauth2/v3/certs")
            .build();

    var issuerCheck = new JwtClaimValidator<String>(
        "iss",
        issuer -> "https://accounts.google.com".equals(issuer)
            || "accounts.google.com".equals(issuer));

    var audienceCheck = new JwtClaimValidator<List<String>>(
        "aud",
        audiences -> audiences != null && audiences.contains(googleClientId));

    var expirationRequired =
        new JwtClaimValidator<Instant>("exp", Objects::nonNull);

    googleDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
        JwtValidators.createDefault(),
        issuerCheck,
        audienceCheck,
        expirationRequired));
  }

  /**
   * Exchanges a GitHub code, verifies the user, and issues an application JWT.
   *
   * @param request the authorization code and PKCE exchange details
   * @return the application's signed access token
   */
  public String exchangeGithub(OAuthCodeRequest request) {
    requireAllowedRedirect(request.redirectUri(), githubRedirectUris);

    TokenResponse tokens = exchangeCode(
        "https://github.com/login/oauth/access_token",
        request,
        githubClientId,
        githubClientSecret);

    String accessToken = tokens.accessToken();
    if (accessToken == null || accessToken.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "GitHub did not return an access token");
    }

    GithubUser profile = providerRequest(() ->
        restClient.get()
            .uri("https://api.github.com/user")
            .headers(headers -> headers.setBearerAuth(accessToken))
            .header("User-Agent", "Rate-My-Duck")
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .body(GithubUser.class));

    if (profile == null || profile.id() <= 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "GitHub did not return a valid user");
    }

    List<GithubEmail> emails = providerRequest(() ->
        restClient.get()
            .uri("https://api.github.com/user/emails?per_page=100")
            .headers(headers -> headers.setBearerAuth(accessToken))
            .header("User-Agent", "Rate-My-Duck")
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .body(new ParameterizedTypeReference<List<GithubEmail>>() {}));

    String email = null;
    if (emails != null) {
      for (GithubEmail candidate : emails) {
        if (candidate.primary()
            && candidate.verified()
            && candidate.email() != null
            && !candidate.email().isBlank()) {
          email = candidate.email();
          break;
        }
      }
    }

    if (email == null) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "A verified primary GitHub email is required");
    }

    return issueAppToken(
        "github",
        Long.toString(profile.id()),
        profile.login(),
        profile.avatarUrl(),
        email);
  }

  /**
   * Exchanges a Google web code and verifies its ID token before issuing a JWT.
   *
   * @param request the authorization code and PKCE exchange details
   * @return the application's signed access token
   */
  public String exchangeGoogle(OAuthCodeRequest request) {
    requireAllowedRedirect(request.redirectUri(), googleRedirectUris);

    TokenResponse tokens = exchangeCode(
        "https://oauth2.googleapis.com/token",
        request,
        googleClientId,
        googleClientSecret);

    if (tokens.idToken() == null || tokens.idToken().isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Google did not return an identity token");
    }

    Jwt identity;
    try {
      identity = googleDecoder.decode(tokens.idToken());
    } catch (JwtException exception) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Google identity verification failed");
    }

    String authorizedParty = identity.getClaimAsString("azp");
    if ((authorizedParty != null && !googleClientId.equals(authorizedParty))
        || (identity.getAudience().size() > 1 && authorizedParty == null)) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Unexpected Google authorized party");
    }

    return issueGoogleIdentity(identity);
  }

  /**
   * Verifies a Google native ID token and issues an application JWT.
   *
   * @param idToken the ID token returned by native Google Sign-In
   * @return the application's signed access token
   */
  public String exchangeGoogleIdToken(String idToken) {
    if (idToken == null || idToken.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Google ID token is required");
    }

    Jwt identity;
    try {
      identity = googleDecoder.decode(idToken);
    } catch (JwtException exception) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Google identity verification failed");
    }

    return issueGoogleIdentity(identity);
  }

  private String issueGoogleIdentity(Jwt identity) {
    String providerUserId = identity.getSubject();
    if (providerUserId == null || providerUserId.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Google identity is missing its subject");
    }

    String email = identity.getClaimAsString("email");
    if (!Boolean.TRUE.equals(identity.getClaimAsBoolean("email_verified"))
        || email == null
        || email.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "A verified Google email is required");
    }

    return issueAppToken(
        "google",
        providerUserId,
        identity.getClaimAsString("name"),
        identity.getClaimAsString("picture"),
        email);
  }

  private void requireAllowedRedirect(String redirectUri, List<String> allowedUris) {
    if (redirectUri == null || !allowedUris.contains(redirectUri)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Redirect URI is not allowed");
    }
  }

  private TokenResponse exchangeCode(
      String endpoint,
      OAuthCodeRequest request,
      String clientId,
      String clientSecret) {

    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "authorization_code");
    form.add("client_id", clientId);
    form.add("client_secret", clientSecret);
    form.add("code", request.code());
    form.add("code_verifier", request.codeVerifier());
    form.add("redirect_uri", request.redirectUri());

    TokenResponse tokens = providerRequest(() ->
        restClient.post()
            .uri(endpoint)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .accept(MediaType.APPLICATION_JSON)
            .body(form)
            .retrieve()
            .body(TokenResponse.class));

    if (tokens == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Provider returned an empty token response");
    }

    if (tokens.error() != null) {
      throw new ResponseStatusException(
          HttpStatus.UNAUTHORIZED, "Provider rejected the authorization exchange");
    }

    return tokens;
  }

  private String issueAppToken(
      String provider,
      String providerUserId,
      String username,
      String profilePic,
      String email) {

    String initialUsername = username;
    if (initialUsername == null || initialUsername.isBlank()) {
      initialUsername = provider + " user";
    }
    if (initialUsername.length() > MAX_USERNAME_LENGTH) {
      initialUsername = initialUsername.substring(0, MAX_USERNAME_LENGTH);
    }

    var user = userService.findOrCreateUser(
        provider, providerUserId, initialUsername, profilePic, email);

    return jwtTokenService.issueToken(user.getUserId());
  }

  private <T> T providerRequest(Supplier<T> action) {
    try {
      return action.get();
    } catch (RestClientResponseException exception) {
      int status = exception.getStatusCode().value();
      if (status == 400 || status == 401) {
        throw new ResponseStatusException(
            HttpStatus.UNAUTHORIZED, "Provider rejected the authorization");
      }

      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Provider request failed");
    } catch (RestClientException exception) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Unable to communicate with the provider");
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record TokenResponse(
      @JsonProperty("access_token") String accessToken,
      @JsonProperty("id_token") String idToken,
      String error) {
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record GithubUser(
      long id,
      String login,
      @JsonProperty("avatar_url") String avatarUrl) {
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record GithubEmail(
      String email,
      boolean primary,
      boolean verified) {
  }
}
