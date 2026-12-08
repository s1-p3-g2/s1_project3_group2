package org.example.backend.restAssured;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.example.backend.auth.JwtTokenService;
import org.example.backend.users.User;
import org.example.backend.users.UserController.ProfileUpdateRequest;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
public class UserRestAssuredTest {

  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres =
      new PostgreSQLContainer("postgres:16-alpine")
          .withDatabaseName("ratemyduck")
          .withUsername("test")
          .withPassword("test");

  @LocalServerPort
  private int port;

  @Autowired
  private JwtTokenService jwtTokenService;

  @Autowired
  private UserService userService;

  @Test
  void protectedProfileReturns401WithoutToken() {
    given().port(port)
        .when().get("/api/me")
        .then().statusCode(401);
  }

  @Test
  void invalidProfileReturns400() {
    User user = userService.findOrCreateUser(
        "github", "invalid-profile", "Invalid Profile", null, "invalid-profile@example.test");

    given().port(port).auth().oauth2(jwtTokenService.issueToken(user.getUserId()))
        .contentType("application/json")
        .body("{\"username\":\"\",\"bio\":null,\"profilePic\":null}")
        .when().patch("/api/users/me")
        .then().statusCode(400);
  }

  @Test
  void nonAdminCannotChangeAdminStatus() {
    User regular = userService.findOrCreateUser(
        "github", "regular-admin-test", "Regular", null, "regular-admin@example.test");
    User target = userService.findOrCreateUser(
        "github", "admin-target-test", "Target", null, "admin-target@example.test");

    given().port(port).auth().oauth2(jwtTokenService.issueToken(regular.getUserId()))
        .contentType("application/json").body("{\"isAdmin\":true}")
        .when().patch("/api/users/{userId}/admin", target.getUserId())
        .then().statusCode(403);
  }

  @Test
  void userCannotAccessOtherAccount() throws Exception {
    User user1 = userService.findOrCreateUser(
        "github",
        "bogus-id-a",
        "User 1",
        null,
        "notreal@not.real"
    );
    long userId1 =user1.getUserId();
    String userToken1 = jwtTokenService.issueToken(userId1);


    User user2 = userService.findOrCreateUser(
        "github",
        "bogus-id-b",
        "User 2",
        null,
        "fictional@fict.tion"
    );
    long userId2 = user2.getUserId();
    String userToken2 = jwtTokenService.issueToken(userId2);

    given().port(port).auth().oauth2(userToken1)
        .when().get("/api/me")
        .then().statusCode(200);

    given().port(port).auth().oauth2(userToken2)
        .when().get("/api/me")
        .then().statusCode(200);

    ProfileUpdateRequest request = new ProfileUpdateRequest(
        "User Two",
        "A shiny new bio",
        "https://example.com/profile.png"
    );

    given().port(port).auth().oauth2(userToken2)
        .contentType("application/json").body(request)
        .when().patch("/api/users/me")
        .then().statusCode(204);

    User unchanged = userService.findUser(userId1);
    User changed = userService.findUser(userId2);

    assertEquals(user1.getUsername(), unchanged.getUsername());
    assertNotEquals(user2.getUsername(), changed.getUsername());
    assertEquals(request.username(), changed.getUsername());
  }
}
