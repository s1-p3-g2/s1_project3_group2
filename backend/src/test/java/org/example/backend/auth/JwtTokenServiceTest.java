package org.example.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description: Tests signing and validation of Rate My Duck access tokens.
 * @since 12/2/2026
 */
class JwtTokenServiceTest {

  private static final String TEST_KEY = "0123456789abcdef0123456789abcdef";
  private static final String OTHER_KEY = "abcdef0123456789abcdef0123456789";
  private static final String ISSUER = "rate-my-duck";
  private static final String AUDIENCE = "rate-my-duck-api";
  private static final Duration TTL = Duration.ofMinutes(15);

  private final JwtTokenService service = tokenService(TEST_KEY, ISSUER, AUDIENCE);

  @Test
  void issuedTokenHasValidSignatureAndDatabaseUserId() {
    String token = service.issueToken(42L);

    var jwt = service.jwtDecoder().decode(token);

    assertEquals("42", jwt.getSubject());
    assertEquals(ISSUER, jwt.getClaimAsString("iss"));
    assertEquals(List.of(AUDIENCE), jwt.getAudience());
    assertEquals(TTL, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
  }

  @Test
  void tokenSignedWithADifferentKeyIsRejected() {
    String token = tokenService(OTHER_KEY, ISSUER, AUDIENCE).issueToken(42L);

    assertRejected(token);
  }

  @Test
  void tokenWithWrongIssuerIsRejected() {
    String token = tokenService(TEST_KEY, "other-issuer", AUDIENCE).issueToken(42L);

    assertRejected(token);
  }

  @Test
  void tokenWithWrongAudienceIsRejected() {
    String token = tokenService(TEST_KEY, ISSUER, "other-api").issueToken(42L);

    assertRejected(token);
  }

  @Test
  void expiredTokenIsRejected() {
    Instant issuedAt = Instant.now().minus(Duration.ofHours(2));
    String token = signClaims(baseClaims(issuedAt).expiresAt(issuedAt.plus(TTL)).build());

    assertRejected(token);
  }

  @Test
  void tokenWithoutExpirationIsRejected() {
    String token = signClaims(baseClaims(Instant.now()).build());

    assertRejected(token);
  }

  private void assertRejected(String token) {
    var decoder = service.jwtDecoder();
    assertThrows(JwtException.class, () -> decoder.decode(token));
  }

  private static JwtTokenService tokenService(String key, String issuer, String audience) {
    String secret = Base64.getEncoder()
        .encodeToString(key.getBytes(StandardCharsets.UTF_8));
    return new JwtTokenService(secret, issuer, audience, TTL);
  }

  private static JwtClaimsSet.Builder baseClaims(Instant issuedAt) {
    return JwtClaimsSet.builder()
        .issuer(ISSUER)
        .subject("42")
        .audience(List.of(AUDIENCE))
        .issuedAt(issuedAt);
  }

  private static String signClaims(JwtClaimsSet claims) {
    var key = new SecretKeySpec(TEST_KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    var encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    var header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }
}