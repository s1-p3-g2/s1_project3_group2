package org.example.backend.duck;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class DuckControllerTest {
    private DuckService duckService;
    private DuckController controller;

    @BeforeEach
    void setUp() {
        duckService = mock(DuckService.class);
        controller = new DuckController(duckService);
    }

    @Test
    void getDuck_returnsDuckFromService() {
        Duck expected = new Duck("Mallard", "duck.png", "A mallard", 7, 42);
        expected.setDuckId(12);
        when(duckService.getDuck(12)).thenReturn(expected);

        Duck actual = controller.getDuck(12);

        assertEquals(expected, actual);
        verify(duckService).getDuck(12);
    }

    @Test
    void getDuck_propagatesServiceErrorsToRestAdvice() {
        ResponseStatusException expected = new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Duck not found");
        when(duckService.getDuck(404)).thenThrow(expected);

        ResponseStatusException actual = assertThrows(
                ResponseStatusException.class,
                () -> controller.getDuck(404));

        assertSame(expected, actual);
        verify(duckService).getDuck(404);
    }

    @Test
    void getAllDucksRanked_returnsRankedDucksFromService() {
        List<Duck> expected = List.of(
                new Duck("Mallard", "mallard.png", "A mallard", 7, 42),
                new Duck("Pekin", "pekin.png", "A Pekin duck", 8, 35));
        when(duckService.getAllDuckRanked()).thenReturn(expected);

        List<Duck> actual = controller.getAllDucksRanked();

        assertEquals(expected, actual);
        verify(duckService).getAllDuckRanked();
    }

    @Test
    void createDuck_passesRequestAndAuthenticationToService() {
        PostDuckRequest request = new PostDuckRequest("Mallard", "duck.png", "A mallard");
        Authentication authentication = mock(Authentication.class);
        PostDuckResponse expected = new PostDuckResponse("Mallard", "duck.png", "A mallard", 7, 42);
        when(duckService.createDuck(request, authentication)).thenReturn(expected);

        ResponseEntity<PostDuckResponse> response = controller.createDuck(request, authentication);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(expected, response.getBody());
        verify(duckService).createDuck(request, authentication);
    }
}
