package org.example.backend.comments;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.example.backend.auth.JwtTokenService;
import org.example.backend.comments.model.CommentEntity;
import org.example.backend.comments.repository.CommentsRepository;
import org.example.backend.duck.Duck;
import org.example.backend.duck.DuckRepository;
import org.example.backend.users.User;
import org.example.backend.users.UserRepository;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class CommentsIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("ratemyduck")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CommentsRepository commentsRepository;

    @Autowired
    private DuckRepository duckRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private JwtTokenService jwtTokenService;

    private int authorId;
    private int otherUserId;
    private int duckId;

    @BeforeEach
    void resetDatabase() {
        commentsRepository.deleteAll();
        duckRepository.deleteAll();
        userRepository.deleteAll();

        User author = userService.findOrCreateUser(
                "github", "comment-test-author", "Comment Author", null,
                "comment-author@example.test");
        User otherUser = userService.findOrCreateUser(
                "github", "comment-test-other", "Other User", null,
                "comment-other@example.test");
        authorId = Math.toIntExact(author.getUserId());
        otherUserId = Math.toIntExact(otherUser.getUserId());

        duckId = duckRepository.save(new Duck(
                        "Comments Test Duck", "https://example.test/duck.png", "Test duck", authorId, 0))
                .getDuckId();
    }

    @Test
    void commentsCanBeReadWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/ducks/{duckId}/comments", duckId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void commentCreationRequiresAuthentication() throws Exception {
        CommentEntity existing = commentsRepository.save(
                new CommentEntity(authorId, duckId, "Existing comment"));

        mockMvc.perform(post("/api/ducks/{duckId}/comments", duckId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Hello duck\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/comments/{commentId}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Updated\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/comments/{commentId}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Updated\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/comments/{commentId}", existing.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUserCreatesCommentWithJwtIdentity() throws Exception {
        mockMvc.perform(post("/api/ducks/{duckId}/comments", duckId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"  Hello duck  \"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, org.hamcrest.Matchers.startsWith(
                        "/api/comments/")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.user_id").value(authorId))
                .andExpect(jsonPath("$.duck_id").value(duckId))
                .andExpect(jsonPath("$.comment").value("Hello duck"));

        org.assertj.core.api.Assertions.assertThat(commentsRepository.findAll())
                .singleElement()
                .extracting("userId")
                .isEqualTo(authorId);
    }

    @Test
    void onlyCommentOwnerCanEditOrDelete() throws Exception {
        var created = commentsRepository.save(new CommentEntity(authorId, duckId, "Original"));
        long commentId = created.getId();

        mockMvc.perform(patch("/api/comments/{commentId}", commentId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherUserId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Not mine\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/api/comments/{commentId}", commentId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Updated by owner\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("Updated by owner"));

        mockMvc.perform(delete("/api/comments/{commentId}", commentId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(otherUserId)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/comments/{commentId}", commentId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authorId)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/comments/{commentId}", commentId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void rejectsBlankAndOverlongCommentTextWithProblemDetails() throws Exception {
        mockMvc.perform(post("/api/ducks/{duckId}/comments", duckId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/api/ducks/{duckId}/comments", duckId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(authorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("comment must be at most 500 characters"));
    }

    private String bearerToken(int userId) {
        return "Bearer " + jwtTokenService.issueToken(userId);
    }
}
