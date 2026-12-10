package org.example.backend.duck;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import java.util.List;
import static org.mockito.Mockito.verify;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

class DuckControllerTest {
    private static final String DUCK_NAME = "Mallard";
    private static final String DUCK_DESCRIPTION = "A mallard";
    private DuckService duckService;
    private DuckController controller;

    @Mock
    private Authentication auth;

    @BeforeEach
    void setUp() throws Exception {
        duckService = mock(DuckService.class);
        controller = new DuckController(duckService);
    }

    @AfterEach
    void tearDown() {
        reset(duckService);
    }

    @Test
    void getDuck_returnsDuckFromService() {
        Duck expected = new Duck(DUCK_NAME, "duck.png", DUCK_DESCRIPTION, 7, 42);
        expected.setDuckId(12);
        when(duckService.getDuck(12)).thenReturn(expected);

        Duck actual = controller.getDuck(12);

        assertEquals(expected, actual);
        verify(duckService).getDuck(12);
    }

    @Test
    void getAllDucksRanked_returnsRankedDucksFromService() {
        List<Duck> expected = List.of(
                new Duck(DUCK_NAME, "mallard.png", DUCK_DESCRIPTION, 7, 42),
                new Duck("Pekin", "pekin.png", "A Pekin duck", 8, 35)
        );
        when(duckService.getAllDuckRanked()).thenReturn(expected);

        List<Duck> actual = controller.getAllDucksRanked();

        assertEquals(expected, actual);
        verify(duckService).getAllDuckRanked();
    }

    @Test
    void createDuck_returnsCreatedResponse() {
        PostDuckRequest request = new PostDuckRequest(DUCK_NAME, "duck.png", DUCK_DESCRIPTION);
        PostDuckResponse expected = new PostDuckResponse(DUCK_NAME, DUCK_DESCRIPTION, "duck.png", 7, 42);
        when(duckService.createDuck(request, auth)).thenReturn(expected);

        ResponseEntity<PostDuckResponse> response = controller.createDuck(request, auth);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(expected, response.getBody());
    }
}