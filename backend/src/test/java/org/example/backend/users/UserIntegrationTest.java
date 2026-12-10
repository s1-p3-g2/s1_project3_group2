package org.example.backend.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * @author Victoria Ha
 * @version 0.1.0
 * Description: tests the exceptionhandlers. passes 'happy endings', and fails 'unintended routes'
 * @since 12/9/2026
 */

/**
 * Exercises user routes, services, and persistence together.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class UserIntegrationTest {

  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres =
      new PostgreSQLContainer("postgres:16-alpine");
  private static final String TYPE_PATH = "$.type";
  private static final String TITLE_PATH = "$.title";
  private static final String STATUS_PATH = "$.status";
  private static final String DETAIL_PATH = "$.detail";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UserRepository userRepository;

  private long adminId;
  private long regularUserId;

  @BeforeEach
  void setUp() {
    userRepository.deleteAll();

    User admin = new User(
        "Admin Duck", "github", "user-integration-admin",
        null, null, "admin@example.test");
    admin.setAdmin(true);
    adminId = userRepository.save(admin).getUserId();

    User regularUser = new User(
        "Regular Duck", "google", "user-integration-regular",
        null, null, "regular@example.test");
    regularUserId = userRepository.save(regularUser).getUserId();
  }

  @Test
  void adminCanListStoredUsers() throws Exception {
    mockMvc.perform(get("/api/users").principal(authentication(adminId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray())
        .andExpect(jsonPath("$[?(@.username == 'Admin Duck')]").exists())
        .andExpect(jsonPath("$[?(@.username == 'Regular Duck')]").exists());
  }

  @Test
  void regularUserGetsRfc9457ForbiddenWhenListingUsers() throws Exception {
    mockMvc.perform(get("/api/users").principal(authentication(regularUserId)))
        .andExpect(status().isForbidden())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:user-forbidden"))
        .andExpect(jsonPath(TITLE_PATH).value("Forbidden"))
        .andExpect(jsonPath(STATUS_PATH).value(403))
        .andExpect(jsonPath(DETAIL_PATH)
            .value("Administrator access is required"));
  }

  @Test
  void anonymousCallerGetsRfc9457Unauthorized() throws Exception {
    mockMvc.perform(get("/api/users"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:user-unauthorized"))
        .andExpect(jsonPath(TITLE_PATH).value("Unauthorized"))
        .andExpect(jsonPath(STATUS_PATH).value(401))
        .andExpect(jsonPath(DETAIL_PATH).value("Sign-in is required"));
  }

  @Test
  void userCanUpdateTheirOwnProfile() throws Exception {
    mockMvc.perform(patch("/api/users/me")
            .principal(authentication(regularUserId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "username": "New Duck",
                  "bio": "I like ducks",
                  "profilePic": "https://example.com/duck.png"
                }
                """))
        .andExpect(status().isNoContent());

    User saved = userRepository.findById(regularUserId).orElseThrow();
    assertEquals("New Duck", saved.getUsername());
    assertEquals("I like ducks", saved.getBio());
    assertEquals("https://example.com/duck.png", saved.getProfilePic());
  }

  @Test
  void blankUsernameGetsRfc9457BadRequest() throws Exception {
    mockMvc.perform(patch("/api/users/me")
            .principal(authentication(regularUserId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"username": "   "}
                """))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:user-bad-request"))
        .andExpect(jsonPath(TITLE_PATH).value("Bad Request"))
        .andExpect(jsonPath(STATUS_PATH).value(400))
        .andExpect(jsonPath(DETAIL_PATH)
            .value("Display name cannot be blank"));

    assertEquals(
        "Regular Duck",
        userRepository.findById(regularUserId).orElseThrow().getUsername());
  }

  @Test
  void malformedProfileBodyGetsRfc9457BadRequest() throws Exception {
    mockMvc.perform(patch("/api/users/me")
            .principal(authentication(regularUserId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:user-bad-request"))
        .andExpect(jsonPath(STATUS_PATH).value(400))
        .andExpect(jsonPath(DETAIL_PATH)
            .value("The user request body is malformed or missing."));
  }

  @Test
  void adminCanPromoteAndDemoteUser() throws Exception {
    String endpoint = "/api/users/" + regularUserId + "/admin";

    mockMvc.perform(patch(endpoint)
            .principal(authentication(adminId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"isAdmin": true}
                """))
        .andExpect(status().isNoContent());

    assertTrue(userRepository.findById(regularUserId).orElseThrow().isAdmin());

    mockMvc.perform(patch(endpoint)
            .principal(authentication(adminId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"isAdmin": false}
                """))
        .andExpect(status().isNoContent());

    assertFalse(userRepository.findById(regularUserId).orElseThrow().isAdmin());
  }

  @Test
  void regularUserCannotPromoteThemself() throws Exception {
    mockMvc.perform(patch("/api/users/" + regularUserId + "/admin")
            .principal(authentication(regularUserId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"isAdmin": true}
                """))
        .andExpect(status().isForbidden())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:user-forbidden"));

    assertFalse(userRepository.findById(regularUserId).orElseThrow().isAdmin());
  }

  @Test
  void missingTargetGetsRfc9457NotFound() throws Exception {
    mockMvc.perform(patch("/api/users/999999/admin")
            .principal(authentication(adminId))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"isAdmin": true}
                """))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath(TYPE_PATH)
            .value("urn:ratemyduck:problem:user-not-found"))
        .andExpect(jsonPath(TITLE_PATH).value("Not Found"))
        .andExpect(jsonPath(STATUS_PATH).value(404))
        .andExpect(jsonPath(DETAIL_PATH).value("User not found"));
  }

  private JwtAuthenticationToken authentication(long userId) {
    Jwt jwt = Jwt.withTokenValue("user-integration-test-token")
        .header("alg", "HS256")
        .subject(Long.toString(userId))
        .build();

    return new JwtAuthenticationToken(jwt, List.of());
  }
}
