package org.example.backend.restAssured;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import org.example.backend.auth.JwtTokenService;
import org.example.backend.users.User;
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
class DuckRestAssuredTest {

  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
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
  void creatingDuckBindsCreatorToAuthenticatedUser() {
    User owner = userService.findOrCreateUser(
        "github", "duck-owner", "Duck Owner", null, "duck-owner@example.test");
    User otherUser = userService.findOrCreateUser(
        "github", "duck-other", "Other User", null, "duck-other@example.test");

    String ownerToken = jwtTokenService.issueToken(owner.getUserId());
    String otherUserToken = jwtTokenService.issueToken(otherUser.getUserId());

    int duckId = given()
        .port(port)
        .auth()
        .oauth2(ownerToken)
        .contentType("application/json")
        .body("""
            {
              "name": "Owned Duck",
              "imageLink": "https://example.com/owned-duck.png",
              "description": "Created by the authenticated owner"
            }
            """)
    .when()
        .post("/api/v1/ducks")
    .then()
        .statusCode(201)
        .extract()
        .path("duckId");

    given()
        .port(port)
        .auth()
        .oauth2(otherUserToken)
    .when()
        .get("/api/v1/ducks/{duckId}", duckId)
    .then()
        .statusCode(200)
        .body("creatorId", equalTo(Math.toIntExact(owner.getUserId())));
  }

  @Test
  void unauthenticatedUserCannotCreateDuck() {
    given()
        .port(port)
        .contentType("application/json")
        .body("""
            {
              "name": "Unauthenticated Duck",
              "imageLink": "https://example.com/duck.png",
              "description": "This should not be created"
            }
            """)
    .when()
        .post("/api/v1/ducks")
    .then()
        .statusCode(401);
  }

  @Test
  void invalidDuckReturns400AndMissingDuckReturns404() {
    User owner = userService.findOrCreateUser(
        "github", "duck-status-owner", "Duck Status Owner", null, "duck-status@example.test");

    given().port(port).auth().oauth2(jwtTokenService.issueToken(owner.getUserId()))
        .contentType("application/json")
        .body("{\"name\":\"\",\"imageLink\":\"not-a-url\",\"description\":\"\"}")
        .when().post("/api/v1/ducks")
        .then().statusCode(400);

    given().port(port)
        .when().get("/api/v1/ducks/{duckId}", 999999)
        .then().statusCode(404);
  }
}
