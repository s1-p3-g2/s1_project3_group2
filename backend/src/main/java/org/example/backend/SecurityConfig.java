package org.example.backend;

import jakarta.servlet.DispatcherType;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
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
//        .authorizeHttpRequests(
//            auth ->
//                auth
//                    .dispatcherTypeMatchers(DispatcherType.ERROR)
//                    .permitAll()
//                    .requestMatchers(HttpMethod.OPTIONS, "/**")
//                    .permitAll()
//                    .requestMatchers("/actuator/health/**")
//                    .permitAll()
//                    .requestMatchers(HttpMethod.POST, "/test/token")
//                    .permitAll()
//                    .requestMatchers(HttpMethod.POST, "/auth/github", "/auth/google")
//                    .permitAll()
//                    .requestMatchers("/api/v1/ratings/me/**")
//                    .authenticated()
//                    .requestMatchers("/api/v1/rank/{duckId}")
//                    .permitAll()
//                    .requestMatchers("/api/me")
//                    .authenticated()
//                    .requestMatchers(HttpMethod.GET, "/api/v1/ducks/**")
//                    .permitAll()
//                    .anyRequest()
//                    .authenticated());
            .authorizeHttpRequests(auth -> auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers("/actuator/health/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/test/token").permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/github", "/auth/google").permitAll()
                    .requestMatchers("/api/v1/ratings/me/**").authenticated()
                    .requestMatchers("/api/me").authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/v1/ducks/**").permitAll()
                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/v1/ducks/*/comments",
                            "/api/v1/comments/*"
                    ).permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/ratings/rank/*").permitAll()
                    .anyRequest().authenticated()
            );
    return http.build();
  }

  /**
   * Allows cross-origin requests from the configured Expo frontend origins.
   *
   * <p>Local development defaults to http://localhost:8081. Deployed
   * environments can set APP_ALLOWED_ORIGINS to a comma-separated list.
   *
   * @param allowedOrigins the frontend origins allowed to call the API
   * @return the CORS configuration applied to all routes
   */
  @Bean
  CorsConfigurationSource corsConfigurationSource(
      @Value("${APP_ALLOWED_ORIGINS:http://localhost:8081}") List<String> allowedOrigins) {
    CorsConfiguration config = new CorsConfiguration();

    config.setAllowedOrigins(allowedOrigins);
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    config.setAllowCredentials(false);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
