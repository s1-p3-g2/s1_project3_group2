package org.example.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description:
 * @since 12/2/2026
 */
class JwtTokenServiceTest {

  private static final String TEST_KEY = "0123456789abcdef0123456789abcdef";
  private static final String OTHER_KEY = "abcdef0123456789abcdef0123456789";
  private static final Duration TTL = Duration.ofMinutes(15);

  @Test
  void issuedTokenHasValidSignatureAndDatabaseUserId() {
    String token = signer().issueToken(42L);

    var jwt = decoder(TEST_KEY).decode(token);

    assertEquals("42", jwt.getSubject());
    assertEquals("rate-my-duck", jwt.getClaimAsString("iss"));
    assertEquals(List.of("rate-my-duck-api"), jwt.getAudience());
    assertEquals(TTL, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
  }

  @Test
  void tokenSignedWithADifferentKeyIsRejected() {
    String token = signer().issueToken(42L);
    var otherDecoder = decoder(OTHER_KEY);

    assertThrows(JwtException.class, () -> otherDecoder.decode(token));
  }

  private JwtTokenService signer() {
    String secret = Base64.getEncoder()
        .encodeToString(TEST_KEY.getBytes(StandardCharsets.UTF_8));
    return new JwtTokenService(secret, "rate-my-duck", "rate-my-duck-api", TTL);
  }

  private NimbusJwtDecoder decoder(String key) {
    var secretKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    return NimbusJwtDecoder.withSecretKey(secretKey)
        .macAlgorithm(MacAlgorithm.HS256)
        .build();
  }
}