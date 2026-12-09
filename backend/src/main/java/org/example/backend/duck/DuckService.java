package org.example.backend.duck;

import java.util.List;
import org.example.backend.users.User;
import org.example.backend.users.UserService;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DuckService {
    private final DuckRepository duckRepository;
    private final UserService userService;

    public DuckService(DuckRepository duckRepository, UserService userService) {
        this.duckRepository = duckRepository;
        this.userService = userService;
    }

    @Transactional
    public PostDuckResponse createDuck(PostDuckRequest request, Authentication authentication) {
        User creator = userService.requireUser(authentication);

        if (request == null
                || isBlank(request.name())
                || isBlank(request.imageLink())
                || isBlank(request.description())) {
            throw new IllegalArgumentException("Duck name, image link, and description are required");
        }

        int creatorId = Math.toIntExact(creator.getUserId());
        Duck savedDuck = duckRepository.save(new Duck(
                request.name(),
                request.imageLink(),
                request.description(),
                creatorId,
                0));

        return new PostDuckResponse(
                savedDuck.getName(),
                savedDuck.getImageLink(),
                savedDuck.getDescription(),
                savedDuck.getCreatorId(),
                savedDuck.getDuckId());
    }

    @Transactional(readOnly = true)
    public Duck getDuck(Integer duckId) {
        if (duckId == null || duckId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "duck_id must be positive");
        }

        return duckRepository.findById(duckId)
                .orElseThrow(() -> new EmptyResultDataAccessException(
                        "Duck with id " + duckId + " does not exist", 1));
    }

    @Transactional(readOnly = true)
    public List<Duck> getAllDuckRanked() {
        return duckRepository.findAllByOrderByRatingScoreDesc();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
