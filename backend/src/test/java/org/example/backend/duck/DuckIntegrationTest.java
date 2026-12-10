package org.example.backend.duck;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.example.backend.auth.JwtTokenService;
import org.example.backend.comments.repository.CommentsRepository;
import org.example.backend.rating.RatingRepository;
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
class DuckIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("ratemyduck")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DuckRepository duckRepository;

    @Autowired
    private RatingRepository ratingRepository;

    @Autowired
    private CommentsRepository commentsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private JwtTokenService jwtTokenService;

    private int creatorId;

    @BeforeEach
    void resetDatabase() {
        commentsRepository.deleteAll();
        ratingRepository.deleteAll();
        duckRepository.deleteAll();
        userRepository.deleteAll();

        User creator = userService.findOrCreateUser(
                "github",
                "duck-integration-test-user",
                "Duck Integration Tester",
                null,
                "duck-integration-test@example.test");
        creatorId = Math.toIntExact(creator.getUserId());
    }

    @Test
    void createDuck_persistsAndReturnsCreatedDuck() throws Exception {
        mockMvc.perform(post("/api/v1/ducks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .content("""
                                {
                                  "name": "Test Mallard",
                                  "imageLink": "https://example.test/mallard.png",
                                  "description": "A duck created by an integration test.",
                                  "creator_id": %d
                                }
                                """.formatted(creatorId + 1)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.name").value("Test Mallard"))
                .andExpect(jsonPath("$.image_link").value("https://example.test/mallard.png"))
                .andExpect(jsonPath("$.description")
                        .value("A duck created by an integration test."))
                .andExpect(jsonPath("$.creator_id").value(creatorId))
                .andExpect(jsonPath("$.duck_id").isNumber());

        org.junit.jupiter.api.Assertions.assertEquals(1, duckRepository.count());
    }

    @Test
    void getDuck_returnsPersistedDuck() throws Exception {
        Duck savedDuck = duckRepository.save(new Duck(
                "Saved Mallard", "https://example.test/saved.png", "Already in the database.",
                creatorId, 4));

        mockMvc.perform(get("/api/v1/ducks/{duckId}", savedDuck.getDuckId()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.duckId").value(savedDuck.getDuckId()))
                .andExpect(jsonPath("$.name").value("Saved Mallard"))
                .andExpect(jsonPath("$.imageLink").value("https://example.test/saved.png"))
                .andExpect(jsonPath("$.description").value("Already in the database."))
                .andExpect(jsonPath("$.creatorId").value(creatorId))
                .andExpect(jsonPath("$.ratingScore").value(4));
    }

    @Test
    void getAllDucksRanked_returnsDucksInRatingOrder() throws Exception {
        duckRepository.save(new Duck(
                "Lower Ranked", "https://example.test/lower.png", "Lower score.", creatorId, 2));
        Duck topDuck = duckRepository.save(new Duck(
                "Top Ranked", "https://example.test/top.png", "Higher score.", creatorId, 9));

        mockMvc.perform(get("/api/v1/ducks/allRanked"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].duckId").value(topDuck.getDuckId()))
                .andExpect(jsonPath("$[0].name").value("Top Ranked"))
                .andExpect(jsonPath("$[1].name").value("Lower Ranked"));
    }

    @Test
    void createDuck_withBlankField_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/ducks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .content("""
                                {
                                  "name": "  ",
                                  "imageLink": "https://example.test/mallard.png",
                                  "description": "A test duck.",
                                  "creator_id": %d
                                }
                                """.formatted(creatorId)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("The duck request is invalid."));
    }

    @Test
    void createDuck_withoutAuthentication_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/ducks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Test Mallard",
                                  "imageLink": "https://example.test/mallard.png",
                                  "description": "A test duck.",
                                  "creator_id": %d
                                }
                                """.formatted(creatorId)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getDuck_forUnknownId_returnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/ducks/{duckId}", Integer.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail")
                        .value("No duck exists with the requested duck_id."));
    }

    private String bearerToken() {
        return "Bearer " + jwtTokenService.issueToken(creatorId);
    }
}
