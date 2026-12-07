package org.example.backend.duck;

import java.util.List;
import org.springframework.stereotype.Service;
import org.example.backend.users.UserService;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DuckService {
    private final DuckRepository duckRepository;
    private final UserService userService;

    /**
   * Duck service constructor, auto called by Spring Boot on initialization.
   *
   * @param duckRepository The database access object that the service uses to interface with the
   *                         database ducks table
   * @param userService the service that allows you to access users
   */
    public DuckService(DuckRepository duckRepository, UserService userService) {
        this.duckRepository = duckRepository;
        this.userService = userService;
    }

    @Transactional 
    public PostDuckResponse createDuck(PostDuckRequest pdr, Authentication auth){
        //Get the id from the oath error handling is done by userService
        int creatorID = (int) userService.requireUser(auth).getUserId();
        //Check if all they aren't null since if they are the next bit breaks
        if(pdr.name() == null || pdr.imageLink() == null || pdr.description() == null){
            throw new IllegalArgumentException("Fields must not be null");
        }
        
        //check if they aren't blank
        if(pdr.name().isBlank() || pdr.imageLink().isBlank() || pdr.description().isBlank()){
            throw new IllegalArgumentException("Fields must not be blank");
        }

        Duck response = duckRepository.save(new Duck(pdr.name(), pdr.imageLink(),  pdr.description(), creatorID ,0));
        return new PostDuckResponse(response.getName(), response.getImageLink(), response.getDescription(), response.getCreatorId(), response.getDuckId());
    }

    @Transactional(readOnly = true)
    public Duck getDuck(Integer duckId) {
        return duckRepository.findById(duckId)
            .orElseThrow(() ->
                new EmptyResultDataAccessException(
                    "Duck with id " + duckId + " does not exist", 1)
            );
    }

    @Transactional(readOnly = true)
    public List<Duck> getAllDuckRanked(){
        return duckRepository.findAllByOrderByRatingScoreDesc();
    }
}
