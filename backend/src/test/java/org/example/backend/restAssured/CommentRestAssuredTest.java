package org.example.backend.restAssured;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.example.backend.auth.JwtTokenService;
import org.example.backend.comments.model.CommentEntity;
import org.example.backend.comments.repository.CommentsRepository;
import org.example.backend.duck.Duck;
import org.example.backend.duck.DuckRepository;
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
class CommentRestAssuredTest {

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

  @Autowired
  private DuckRepository duckRepository;

  @Autowired
  private CommentsRepository commentsRepository;

  @Test
  void userCannotModifyAnotherUsersComment() {
    User owner = userService.findOrCreateUser(
        "github", "comment-owner", "Comment Owner", null, "comment-owner@example.test");
    User otherUser = userService.findOrCreateUser(
        "github", "comment-other", "Other User", null, "comment-other@example.test");

    Duck duck = duckRepository.save(new Duck(
        "Comment Duck",
        "https://example.com/comment-duck.png",
        "Duck used by the comment ownership test",
        Math.toIntExact(owner.getUserId()),
        0));

    CommentEntity comment = commentsRepository.save(new CommentEntity(
        Math.toIntExact( owner.getUserId()), duck.getDuckId(), "Original comment"));

    String otherUserToken = jwtTokenService.issueToken(otherUser.getUserId());

    given()
        .port(port)
        .auth()
        .oauth2(otherUserToken)
        .contentType("application/json")
        .body("{\"comment\":\"Attempted edit\"}")
    .when()
        .put("/api/comments/{commentId}", comment.getId())
    .then()
        .statusCode(403);

    given()
        .port(port)
        .auth()
        .oauth2(otherUserToken)
    .when()
        .delete("/api/comments/{commentId}", comment.getId())
    .then()
        .statusCode(403);

    CommentEntity unchanged = commentsRepository.findById(comment.getId()).orElseThrow();
    assertEquals("Original comment", unchanged.getComment());
    assertEquals(Math.toIntExact(owner.getUserId()), unchanged.getUserId());
  }
}
