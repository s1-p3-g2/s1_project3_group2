package org.example.backend.duck;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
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
//I need it to exist currently not be perfect, and it would be eye aching to pick them out
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
class DuckIntegrationTest {

  private static final String DUCKS_ENDPOINT = "/api/v1/ducks";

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
  private UserRepository userRepository;

  @Autowired
  private UserService userService;

  private int userId;
  private int duckId;

  @BeforeEach
  void resetDucks() {
    duckRepository.deleteAll();
    userRepository.deleteAll();

    User user = userService.findOrCreateUser(
            "github", "duck-integration-user", "Duck Integration Tester", null,
            "duck-integration-user@example.test");
    userId = Math.toIntExact(user.getUserId());
    duckId = duckRepository.save(new Duck(
                    "Existing Duck", "https://example.com/existing-duck", "An existing duck", userId, 10))
            .getDuckId();

    SecurityContextHolder.getContext().setAuthentication(authentication());
  }

  @AfterEach
  void clearAuthentication() {
    SecurityContextHolder.clearContext();
  }

  private JwtAuthenticationToken authentication() {
    Jwt jwt = Jwt.withTokenValue("duck-integration-test-token")
            .header("alg", "HS256")
            .subject(Integer.toString(userId))
            .build();
    return new JwtAuthenticationToken(jwt, List.of());
  }

  @Test
  void createDuckReturnsCreatedDuck() throws Exception {
    mockMvc.perform(post(DUCKS_ENDPOINT)
                    .principal(authentication())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"New Duck\",\"imageLink\":"
                            + "\"https://example.com/new-duck\",\"description\":\"A new duck\"}"))
            .andExpect(status().isCreated())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.name").value("New Duck"))
            .andExpect(jsonPath("$.imageLink").value("https://example.com/new-duck"))
            .andExpect(jsonPath("$.description").value("A new duck"))
            .andExpect(jsonPath("$.creatorId").value(userId))
            .andExpect(jsonPath("$.duckId").isNumber());
  }

  @Test
  void createDuckRejectsBlankFields() throws Exception {
    mockMvc.perform(post(DUCKS_ENDPOINT)
                    .principal(authentication())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"  \",\"imageLink\":\"https://example.com/duck\","
                            + "\"description\":\"A duck\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("urn:ratemyduck:problem:duck-bad-request"))
            .andExpect(jsonPath("$.title").value("Bad Request"))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.detail").value("The duck request is invalid."));
  }

  @Test
  void createDuckRejectsNullFields() throws Exception {
    mockMvc.perform(post(DUCKS_ENDPOINT)
                    .principal(authentication())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":null,\"imageLink\":\"https://example.com/duck\","
                            + "\"description\":\"A duck\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("urn:ratemyduck:problem:duck-bad-request"))
            .andExpect(jsonPath("$.title").value("Bad Request"))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.detail").value("The duck request is invalid."));
  }

  @Test
  void getDuckReturnsDuck() throws Exception {
    mockMvc.perform(get(DUCKS_ENDPOINT + "/" + duckId)
                    .principal(authentication()))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.duckId").value(duckId))
            .andExpect(jsonPath("$.name").value("Existing Duck"))
            .andExpect(jsonPath("$.ratingScore").value(10));
  }

  @Test
  void getMissingDuckReturnsNotFound() throws Exception {
    mockMvc.perform(get(DUCKS_ENDPOINT + "/999999")
                    .principal(authentication()))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("urn:ratemyduck:problem:duck-not-found"))
            .andExpect(jsonPath("$.title").value("Not Found"))
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.detail")
                    .value("No duck exists with the requested duck_id."));
  }

  @Test
  void getAllDucksRankedReturnsArray() throws Exception {
    duckRepository.save(new Duck(
            "Higher Rated Duck", "https://example.com/higher", "A highly rated duck", userId, 20));

    mockMvc.perform(get(DUCKS_ENDPOINT + "/allRanked")
                    .principal(authentication()))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$").isArray())
            .andExpect(jsonPath("$.length()", org.hamcrest.Matchers.is(2)))
            .andExpect(jsonPath("$[0].name").value("Higher Rated Duck"));
  }
}