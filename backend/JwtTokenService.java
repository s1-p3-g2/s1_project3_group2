package org.example.backend;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
/**
 * Represents a stored app user and their OAuth provider identity.
 *
 * <p>Description: This is the JwtToken signing class
 *
 * @author Victoria Ha
 * @version 0.1.1
 * @since 11/27/2026
 */

/** Issues signed access tokens for Rate My Duck users. */
@Service
public class JwtTokenService {

  private final JwtEncoder encoder;
  private final String issuer;
  private final String audience;
  private final Duration ttl;

  /**
   * Creates the signer using the application's JWT settings.
   *
   * @param secret the Base64-encoded signing key
   * @param issuer the token issuer
   * @param audience the API that accepts the token
   * @param ttl the token lifetime
   */
  public JwtTokenService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.issuer}") String issuer,
      @Value("${app.jwt.audience}") String audience,
      @Value("${app.jwt.ttl}") Duration ttl) {
    byte[] keyBytes = Base64.getDecoder().decode(secret);
    if (keyBytes.length < 32) {
      throw new IllegalArgumentException("JWT_SECRET must decode to at least 32 bytes");
    }

    var key = new SecretKeySpec(keyBytes, "HmacSHA256");
    this.encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    this.issuer = issuer;
    this.audience = audience;
    this.ttl = ttl;
  }

  /**
   * Issues an access token for a user who has completed app sign-in.
   *
   * @param userId the database user ID
   * @return the signed access token
   */
  public String issueToken(long userId) {
    Instant now = Instant.now();
    var claims = JwtClaimsSet.builder()
        .issuer(issuer)
        .subject(Long.toString(userId)) // don't touch
        .audience(List.of(audience))
        .issuedAt(now)
        .expiresAt(now.plus(ttl))
        .build();

    var header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }
}