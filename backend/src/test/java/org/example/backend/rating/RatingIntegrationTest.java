package org.example.backend.rating;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.backend.duck.Duck;
import org.example.backend.duck.DuckRepository;
import org.example.backend.users.User;
import org.example.backend.users.UserRepository;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class RatingIntegrationTest {

  private static final String RATINGS_ENDPOINT = "/api/v1/ratings";
  private static final String DUCK_RATINGS_ENDPOINT = "/api/v1/ratings/ducks/";
  private static final String USER_RATINGS_ENDPOINT = "/api/v1/ratings/users/";
  private static final String DUCK_USER_RATINGS_ENDPOINT = "/api/v1/ratings/ducks/%d/users/%d";
  private static final String TOTAL_ELEMENTS_PATH = "$.totalElements";

  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
      .withDatabaseName("ratemyduck")
      .withUsername("test")
      .withPassword("test");

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private RatingRepository ratingRepository;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private DuckRepository duckRepository;

  @Autowired
  private UserService userService;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  private int userId;
  private int secondUserId;
  private int thirdUserId;
  private int duckId;
  private int secondDuckId;

  @BeforeEach
  void resetRatings() {
    ratingRepository.deleteAll();

    duckRepository.deleteAll();
    userRepository.deleteAll();

    User user = userService.findOrCreateUser(
        "github", "rating-test-user", "Rating Tester", null, "rating-test-user@example.test");
    User secondUser = userService.findOrCreateUser(
        "github", "rating-test-user-2", "Second Rating Tester", null,
        "rating-test-user-2@example.test");
    User thirdUser = userService.findOrCreateUser(
        "github", "rating-test-user-3", "Third Rating Tester", null,
        "rating-test-user-3@example.test");
    userId = Math.toIntExact(user.getUserId());
    secondUserId = Math.toIntExact(secondUser.getUserId());
    thirdUserId = Math.toIntExact(thirdUser.getUserId());
    jdbcTemplate.update("UPDATE users SET is_admin = TRUE WHERE user_id = ?", userId);
    SecurityContextHolder.getContext().setAuthentication(adminAuthentication());

    duckId = duckRepository.save(
            new Duck("Test Duck", "https://example.com/test-duck", "A test duck", userId, 0))
        .getDuckId();
    secondDuckId = duckRepository.save(
            new Duck("Second Test Duck", "https://example.com/test-duck-2", "Another test duck", userId, 0))
        .getDuckId();
  }

  @AfterEach
  void clearAuthentication() {
    SecurityContextHolder.clearContext();
  }

  private JwtAuthenticationToken adminAuthentication() {
    Jwt jwt = Jwt.withTokenValue("rating-integration-test-token")
        .header("alg", "HS256")
        .subject(Integer.toString(userId))
        .build();

    return new JwtAuthenticationToken(jwt, List.of());
  }

  @Test
  void httpRatingCreateTest() throws Exception {
    mockMvc.perform(post(RATINGS_ENDPOINT)
            .principal(adminAuthentication())
            .contentType(MediaType.APPLICATION_JSON)
            .content(String.format(
                "{\"userId\":%d,\"duckId\":%d,\"isPositive\":false}", userId, duckId)))
        .andExpect(status().isCreated())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.userId").value(userId))
        .andExpect(jsonPath("$.duckId").value(duckId))
        .andExpect(jsonPath("$.isPositive").value(false));
  }

  @Test
  void httpRatingUpdateTest() throws Exception {
    ratingRepository.save(new Rating(userId, duckId, false));

    mockMvc.perform(put(RATINGS_ENDPOINT)
            .principal(adminAuthentication())
            .contentType(MediaType.APPLICATION_JSON)
            .content(String.format(
                "{\"userId\":%d,\"duckId\":%d,\"isPositive\":true}", userId, duckId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isPositive").value(true));
  }

  @Test
  void httpRatingGetTest() throws Exception {
    ratingRepository.save(new Rating(userId, duckId, false));

    mockMvc.perform(get(String.format(DUCK_USER_RATINGS_ENDPOINT, duckId, userId))
            .principal(adminAuthentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isPositive").value(false));

    mockMvc.perform(get(USER_RATINGS_ENDPOINT + userId)
            .principal(adminAuthentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TOTAL_ELEMENTS_PATH).value(1))
        .andExpect(jsonPath("$.content[0].duckId").value(duckId));

    mockMvc.perform(get(DUCK_RATINGS_ENDPOINT + duckId)
            .principal(adminAuthentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TOTAL_ELEMENTS_PATH).value(1));
  }

  @Test
  void httpRatingDeleteTest() throws Exception {
    ratingRepository.save(new Rating(userId, duckId, false));
    mockMvc.perform(delete(String.format(DUCK_USER_RATINGS_ENDPOINT, duckId, userId))
            .principal(adminAuthentication()))
        .andExpect(status().isNoContent());

    assertTrue(ratingRepository.findByRatingId_DuckIdAndRatingId_UserId(duckId, userId).isEmpty());
  }

  @Test
  void ratingsCollectionReturnsSpringPageShape() throws Exception {
    ratingRepository.save(new Rating(secondUserId, secondDuckId, true));

    mockMvc.perform(get(RATINGS_ENDPOINT)
            .principal(adminAuthentication()))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.content").isArray())
        .andExpect(jsonPath(TOTAL_ELEMENTS_PATH).value(1))
        .andExpect(jsonPath("$.content[0].userId").value(secondUserId));
  }

  @Test
  void duplicateRatingReturnsConflict() throws Exception {
    ratingRepository.save(new Rating(userId, duckId, false));

    mockMvc.perform(post(RATINGS_ENDPOINT)
            .principal(adminAuthentication())
            .contentType(MediaType.APPLICATION_JSON)
            .content(String.format(
                "{\"userId\":%d,\"duckId\":%d,\"isPositive\":true}", userId, duckId)))
        .andExpect(status().isConflict());
  }

  @Test
  void ratingErrorsUseRfc9457ProblemDetails() throws Exception {
    mockMvc.perform(get(String.format(DUCK_USER_RATINGS_ENDPOINT, duckId, userId))
            .principal(adminAuthentication()))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.type").value("urn:ratemyduck:problem:rating-not-found"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.detail").value("getRating: Requested rating doesnt exist"));
  }

  @Test
  void missingRatingReturnsNotFound() throws Exception {
    mockMvc.perform(get(String.format(DUCK_USER_RATINGS_ENDPOINT, duckId, userId))
            .principal(adminAuthentication()))
        .andExpect(status().isNotFound());

    mockMvc.perform(delete(String.format(DUCK_USER_RATINGS_ENDPOINT, duckId, userId))
            .principal(adminAuthentication()))
        .andExpect(status().isNotFound());
  }

  @Test
  void filteredEmptyPagesReturnOk() throws Exception {
    mockMvc.perform(get(DUCK_RATINGS_ENDPOINT + duckId)
            .principal(adminAuthentication())
            .param("page", "0")
            .param("size", "20"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isEmpty())
        .andExpect(jsonPath(TOTAL_ELEMENTS_PATH).value(0));

    mockMvc.perform(get(USER_RATINGS_ENDPOINT + userId)
            .principal(adminAuthentication())
            .param("page", "0")
            .param("size", "20"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isEmpty())
        .andExpect(jsonPath(TOTAL_ELEMENTS_PATH).value(0));
  }

  @Test
  void alternateDeleteRouteDeletesRating() throws Exception {
    ratingRepository.save(new Rating(userId, duckId, false));

    mockMvc.perform(delete(String.format(DUCK_USER_RATINGS_ENDPOINT, duckId, userId))
            .principal(adminAuthentication()))
        .andExpect(status().isNoContent());

    assertTrue(ratingRepository.findByRatingId_DuckIdAndRatingId_UserId(duckId, userId).isEmpty());
  }

  @Test
  void pageAndSizeParametersAreApplied() throws Exception {
    ratingRepository.saveAll(List.of(
        new Rating(userId, duckId, false),
        new Rating(secondUserId, duckId, true),
        new Rating(thirdUserId, duckId, true)
    ));

    mockMvc.perform(get(DUCK_RATINGS_ENDPOINT + duckId)
            .principal(adminAuthentication())
            .param("page", "1")
            .param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.number").value(1))
        .andExpect(jsonPath("$.size").value(2))
        .andExpect(jsonPath(TOTAL_ELEMENTS_PATH).value(3))
        .andExpect(jsonPath("$.content.length()").value(1));
  }
}
