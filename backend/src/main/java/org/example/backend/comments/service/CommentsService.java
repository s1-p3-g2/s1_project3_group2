package org.example.backend.comments.service;

import java.util.List;
import org.example.backend.comments.dto.CommentResponse;
import org.example.backend.comments.dto.CommentTextRequest;
import org.example.backend.comments.dto.CreateCommentRequest;
import org.example.backend.comments.model.CommentEntity;
import org.example.backend.comments.repository.CommentsRepository;
import org.example.backend.duck.DuckRepository;
import org.example.backend.users.User;
import org.example.backend.users.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class CommentsService {

    private static final int MAX_COMMENT_LENGTH = 500;

    private final CommentsRepository commentsRepository;
    private final DuckRepository duckRepository;
    private final UserService userService;

    public CommentsService(
            CommentsRepository commentsRepository,
            DuckRepository duckRepository,
            UserService userService) {
        this.commentsRepository = commentsRepository;
        this.duckRepository = duckRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getForDuck(Integer duckId) {
        validateId(duckId, "duck_id");
        requireDuck(duckId);
        return commentsRepository.findAllByDuckIdOrderByIdAsc(duckId).stream()
                .map(CommentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CommentResponse getById(Long commentId) {
        return CommentResponse.from(findById(commentId));
    }

    public CommentResponse create(
            Integer duckId,
            CreateCommentRequest request,
            Authentication authentication) {
        User author = userService.requireUser(authentication);
        validateId(duckId, "duck_id");
        requireDuck(duckId);

        String text = validateText(request == null ? null : request.comment());
        int authorId = Math.toIntExact(author.getUserId());
        return CommentResponse.from(commentsRepository.save(
                new CommentEntity(authorId, duckId, text)));
    }

    public CommentResponse replace(
            Long commentId,
            CommentTextRequest request,
            Authentication authentication) {
        User author = userService.requireUser(authentication);
        CommentEntity entity = findOwnedComment(commentId, author);
        entity.setComment(validateText(request == null ? null : request.comment()));
        return CommentResponse.from(commentsRepository.save(entity));
    }

    public CommentResponse patch(
            Long commentId,
            CommentTextRequest request,
            Authentication authentication) {
        // The only editable field is comment text, so PATCH and PUT share validation.
        return replace(commentId, request, authentication);
    }

    public void delete(Long commentId, Authentication authentication) {
        User author = userService.requireUser(authentication);
        commentsRepository.delete(findOwnedComment(commentId, author));
    }

    private CommentEntity findOwnedComment(Long commentId, User author) {
        CommentEntity entity = findById(commentId);
        if (!entity.getUserId().equals(Math.toIntExact(author.getUserId()))) {
            throw new CommentForbiddenException();
        }
        return entity;
    }

    private CommentEntity findById(Long commentId) {
        validateId(commentId, "comment_id");
        return commentsRepository.findById(commentId)
                .orElseThrow(() -> new CommentNotFoundException(commentId));
    }

    private void requireDuck(Integer duckId) {
        if (!duckRepository.existsById(duckId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Duck " + duckId + " was not found");
        }
    }

    private void validateId(Number id, String fieldName) {
        if (id == null || id.longValue() <= 0) {
            throw new InvalidCommentException(fieldName + " must be a positive integer");
        }
    }

    private String validateText(String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidCommentException("comment must not be blank");
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_COMMENT_LENGTH) {
            throw new InvalidCommentException("comment must be at most 500 characters");
        }
        return trimmed;
    }
}
