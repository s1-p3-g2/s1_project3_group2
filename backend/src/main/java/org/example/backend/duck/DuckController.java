package org.example.backend.duck;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Allows access for the api to the duck service which actually does things
 * DuckController
 */
@RestController
public class DuckController {
    private final DuckService duckService;
    /**
     * This is what allows the duck service to be injected
     * @param duckService
     */
    public DuckController(DuckService duckService) {
        this.duckService = duckService;
    }

    
    @PostMapping("api/v1/ducks")
        /**
         * Takes in a post duck request
         * @param pdr
         * @param auth
         * @return Reponse entity which tells you the status
         * wrapping a PostDuckResponse which tells you what the new duck looks like
         */
        public ResponseEntity<PostDuckResponse> createDuck(@RequestBody PostDuckRequest pdr, Authentication auth){
            PostDuckResponse createdDuck = duckService.createDuck(pdr, auth);

            return ResponseEntity.status(HttpStatus.CREATED).body(createdDuck);
            
    }

    /**
     * Get a specific singular duck
     * @param duckId
     * @return
     */
    @GetMapping("api/v1/ducks/{duckId}")
    public Duck getDuck(@PathVariable int duckId){
        return duckService.getDuck(duckId);
    }

    /**
     * Get all the ducks ordered by rating score descending
     * @return
     */
    @GetMapping("api/v1/ducks/allRanked")
    public List<Duck> getAllDucksRanked(){
        return duckService.getAllDuckRanked();
    }

    /**
     * If the inputs are done incorrectly this is called
     * @param exception
     * @return Response Entity telling you that it was a bad request
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of(
            "error", "Bad request",
            "message", exception.getMessage()
        ));
    }

    /**
     * If there's nothing to find this is called
     * @param exception
     * @return Response entity detailing that it couldn't be found
     */
    @ExceptionHandler(EmptyResultDataAccessException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(EmptyResultDataAccessException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
            "error", "Duck not found",
            "message", "No duck exists with the requested duck_id"
        ));
    }

    /**
     * If a general database error happens this is called
     * @param exception
     * @return Response entity detailing that the database itself failed
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, String>> handleDatabaseError(DataAccessException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
            "error", "Database error",
            "message", "The duck could not be processed"
        ));
    }
}
