package org.example.backend.restAssured;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.example.backend.auth.JwtTokenService;
import org.example.backend.duck.Duck;
import org.example.backend.duck.DuckRepository;
import org.example.backend.rating.Rating;
import org.example.backend.rating.RatingRepository;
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
public class RatingRestAssuredTest {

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

  @Autowired
  private DuckRepository duckRepository;

  @Autowired
  private RatingRepository ratingRepository;

  @Test
  void userCannotAccessUnownedRating() throws Exception {
    User user1 = userService.findOrCreateUser(
        "github",
        "bogus-id-a",
        "User 1",
        null,
        "notreal@not.real"
    );
    int userId1 = Math.toIntExact(user1.getUserId());
    String userToken1 = jwtTokenService.issueToken(userId1);


    User user2 = userService.findOrCreateUser(
        "github",
        "bogus-id-b",
        "User 2",
        null,
        "fictional@fict.tion"
    );
    int userId2 = Math.toIntExact(user2.getUserId());
    String userToken2 = jwtTokenService.issueToken(userId2);


    Duck duck = duckRepository.save(
        new Duck(
            "Fake Duck",
            "Fuck",
            "Use this wombo when you are creating a test",
            userId1,
            0));

    int duckId = duck.getDuckId();

    Rating rating = ratingRepository.save(
        new Rating(userId1, duckId, true)
    );


    given().port(port).auth().oauth2(userToken1)
        .when().get("/api/v1/ratings/me/{duckId}", duckId)
        .then().statusCode(200);

    given().port(port).auth().oauth2(userToken2)
        .when().get("/api/v1/ratings/me/{duckId}", duckId)
        .then().statusCode(404);

    given().port(port).auth().oauth2(userToken2)
        .contentType("application/json").body("false")
        .when().put("/api/v1/ratings/me/{duckId}", duckId)
        .then().statusCode(404);

    given().port(port).auth().oauth2(userToken2)
        .when().delete("/api/v1/ratings/me/{duckId}", duckId)
        .then().statusCode(404);

    Rating unchanged =
        ratingRepository
            .findByRatingId_DuckIdAndRatingId_UserId(duckId, userId1)
            .orElseThrow();

    assertTrue(unchanged.isPositive());
  }

  @Test
  void ratingsRequireAuthenticationAndValidateBadIds() {
    given().port(port)
        .when().get("/api/v1/ratings/me/{duckId}", 1)
        .then().statusCode(401);

    User user = userService.findOrCreateUser(
        "github", "rating-status-user", "Rating Status", null, "rating-status@example.test");
    String token = jwtTokenService.issueToken(user.getUserId());

    given().port(port).auth().oauth2(token)
        .contentType("application/json")
        .body("not-json")
        .when().post("/api/v1/ratings")
        .then().statusCode(400);
  }
}
