package org.example.backend.users;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.equalTo;

import org.example.backend.auth.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Tests user endpoints over real HTTP with security and PostgreSQL enabled.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserRestAssuredIntegrationTest {

  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres =
      new PostgreSQLContainer("postgres:16-alpine");

  @Value("${local.server.port}")
  private int port;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private JwtTokenService jwtTokenService;

  private long adminId;
  private long regularUserId;

  @BeforeEach
  void setUp() {
    userRepository.deleteAll();

    User admin = new User(
        "Admin Duck", "github", "rest-assured-admin",
        null, null, "admin-rest@example.test");
    admin.setAdmin(true);
    adminId = userRepository.save(admin).getUserId();

    User regularUser = new User(
        "Regular Duck", "google", "rest-assured-user",
        null, null, "user-rest@example.test");
    regularUserId = userRepository.save(regularUser).getUserId();
  }

  @Test
  void adminCanListUsersOverHttp() {
    given()
        .port(port)
        .auth().oauth2(tokenFor(adminId))
        .when()
        .get("/api/users")
        .then()
        .statusCode(200)
        .body("size()", equalTo(2));
  }

  @Test
  void invalidProfileReturnsRfc9457BadRequest() {
    given()
        .port(port)
        .auth().oauth2(tokenFor(regularUserId))
        .contentType(MediaType.APPLICATION_JSON_VALUE)
        .body("""
            {"username": "   "}
            """)
        .when()
        .patch("/api/users/me")
        .then()
        .statusCode(400)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
        .body("type", equalTo("urn:ratemyduck:problem:user-bad-request"))
        .body("status", equalTo(400))
        .body("detail", equalTo("Display name cannot be blank"));

    assertEquals(
        "Regular Duck",
        userRepository.findById(regularUserId).orElseThrow().getUsername());
  }

  @Test
  void missingTokenReturnsUnauthorized() {
    given()
        .port(port)
        .when()
        .get("/api/users")
        .then()
        .statusCode(401);
  }

  @Test
  void regularUserCannotListUsers() {
    given()
        .port(port)
        .auth().oauth2(tokenFor(regularUserId))
        .when()
        .get("/api/users")
        .then()
        .statusCode(403)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
        .body("type", equalTo("urn:ratemyduck:problem:user-forbidden"))
        .body("detail", equalTo("Administrator access is required"));
  }

  @Test
  void adminGetsNotFoundForMissingTarget() {
    given()
        .port(port)
        .auth().oauth2(tokenFor(adminId))
        .contentType(MediaType.APPLICATION_JSON_VALUE)
        .body("""
            {"isAdmin": true}
            """)
        .when()
        .patch("/api/users/999999/admin")
        .then()
        .statusCode(404)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
        .body("type", equalTo("urn:ratemyduck:problem:user-not-found"))
        .body("detail", equalTo("User not found"));
  }

  @Test
  void adminCanPromoteAndDemoteUser() {
    String endpoint = "/api/users/" + regularUserId + "/admin";

    given()
        .port(port)
        .auth().oauth2(tokenFor(adminId))
        .contentType(MediaType.APPLICATION_JSON_VALUE)
        .body("""
            {"isAdmin": true}
            """)
        .when()
        .patch(endpoint)
        .then()
        .statusCode(204);

    assertTrue(userRepository.findById(regularUserId).orElseThrow().isAdmin());

    given()
        .port(port)
        .auth().oauth2(tokenFor(adminId))
        .contentType(MediaType.APPLICATION_JSON_VALUE)
        .body("""
            {"isAdmin": false}
            """)
        .when()
        .patch(endpoint)
        .then()
        .statusCode(204);

    assertFalse(userRepository.findById(regularUserId).orElseThrow().isAdmin());
  }

  private String tokenFor(long userId) {
    return jwtTokenService.issueToken(userId);
  }
}