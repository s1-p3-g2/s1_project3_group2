package org.example.backend;

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configures stateless JWT authentication, route permissions, and frontend access.
 *
 * @author Paul Conner & Victoria Ha
 * @version 0.2.0
 * @since 12/5/2026
 */
@Configuration
public class SecurityConfig {

  private static final String RATINGS_PATH = "/api/v1/ratings";
  private static final String RATINGS_SUBPATHS = "/api/v1/ratings/**";

  /**
   * Builds the stateless security filter chain.
   *
   * <p>OAuth provider authorization-code exchange is handled by the public
   * {@code /auth/**} endpoints. Spring Security does not manage an OAuth login
   * page or server-side login session.
   *
   * @param http the HTTP security configuration
   * @return the configured security filter chain
   * @throws Exception if the security configuration cannot be built
   */
  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .cors(cors -> {})
        .sessionManagement(
            sessions ->
                sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(requestCache -> requestCache.disable())
        .oauth2ResourceServer(server -> server.jwt(jwt -> {}))
        .authorizeHttpRequests(
            auth ->
                auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()
                    .requestMatchers("/actuator/health/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/github", "/auth/google")
                    .permitAll()
                    .requestMatchers("/api/v1/ratings/me/**")
                    .authenticated()
                    .requestMatchers("/api/me")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, RATINGS_PATH, RATINGS_SUBPATHS)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, RATINGS_PATH, RATINGS_SUBPATHS)
                    .permitAll()
                    .requestMatchers(HttpMethod.PUT, RATINGS_PATH, RATINGS_SUBPATHS)
                    .permitAll()
                    .requestMatchers(HttpMethod.DELETE, RATINGS_PATH, RATINGS_SUBPATHS)
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/ducks/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated());

    return http.build();
  }

  /**
   * Allows cross-origin requests from the local Expo frontend.
   *
   * <p>Credentials are disabled because authentication uses an Authorization
   * header instead of a browser session cookie.
   *
   * @return the CORS configuration applied to all routes
   */
  @Bean
  CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();

    config.setAllowedOrigins(List.of("http://localhost:8081"));
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    config.setAllowCredentials(false);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}