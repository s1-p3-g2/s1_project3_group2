package org.example.backend.comments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.backend.comments.dto.CommentTextRequest;
import org.example.backend.comments.dto.CreateCommentRequest;
import org.example.backend.comments.model.CommentEntity;
import org.example.backend.comments.repository.CommentsRepository;
import org.example.backend.comments.service.CommentForbiddenException;
import org.example.backend.comments.service.CommentNotFoundException;
import org.example.backend.comments.service.CommentsService;
import org.example.backend.comments.service.InvalidCommentException;
import org.example.backend.duck.DuckRepository;
import org.example.backend.users.User;
import org.example.backend.users.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentsRepository commentsRepository;

    @Mock
    private DuckRepository duckRepository;

    @Mock
    private UserService userService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private CommentsService commentsService;

    @Test
    void returnsCommentsForDuckInRepositoryOrder() {
        when(duckRepository.existsById(8)).thenReturn(true);
        when(commentsRepository.findAllByDuckIdOrderByIdAsc(8))
                .thenReturn(List.of(comment(2L, 12, 8, "Second"), comment(5L, 14, 8, "Fifth")));

        var results = commentsService.getForDuck(8);

        assertThat(results).extracting("commentId").containsExactly(2L, 5L);
        assertThat(results).extracting("comment").containsExactly("Second", "Fifth");
        verify(commentsRepository).findAllByDuckIdOrderByIdAsc(8);
    }

    @Test
    void returnsCommentById() {
        when(commentsRepository.findById(5L)).thenReturn(Optional.of(comment(5L, 12, 8, "Nice")));

        var result = commentsService.getById(5L);

        assertThat(result.commentId()).isEqualTo(5L);
        assertThat(result.userId()).isEqualTo(12);
        assertThat(result.duckId()).isEqualTo(8);
        assertThat(result.comment()).isEqualTo("Nice");
    }

    @Test
    void createsCommentWithAuthenticatedUserAndTrimsText() {
        authenticateCreator();
        when(duckRepository.existsById(8)).thenReturn(true);
        when(commentsRepository.save(any(CommentEntity.class))).thenAnswer(invocation -> {
            CommentEntity entity = invocation.getArgument(0);
            entity.setId(21L);
            return entity;
        });

        var result = commentsService.create(
                8, new CreateCommentRequest("  Nice duck  "), authentication);

        assertThat(result.commentId()).isEqualTo(21L);
        assertThat(result.userId()).isEqualTo(12);
        assertThat(result.duckId()).isEqualTo(8);
        assertThat(result.comment()).isEqualTo("Nice duck");
    }

    @Test
    void replacesCommentTextAndTrimsIt() {
        authenticateCreator();
        CommentEntity existing = comment(5L, 12, 8, "Original");
        when(commentsRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(commentsRepository.save(existing)).thenReturn(existing);

        var result = commentsService.replace(
                5L, new CommentTextRequest("  Updated  "), authentication);

        assertThat(result.comment()).isEqualTo("Updated");
        verify(commentsRepository).save(existing);
    }

    @Test
    void patchesCommentText() {
        authenticateCreator();
        CommentEntity existing = comment(5L, 12, 8, "Original");
        when(commentsRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(commentsRepository.save(existing)).thenReturn(existing);

        var result = commentsService.patch(5L, new CommentTextRequest("Patched"), authentication);

        assertThat(result.comment()).isEqualTo("Patched");
        verify(commentsRepository).save(existing);
    }

    @Test
    void deletesOwnComment() {
        authenticateCreator();
        CommentEntity existing = comment(5L, 12, 8, "Original");
        when(commentsRepository.findById(5L)).thenReturn(Optional.of(existing));

        commentsService.delete(5L, authentication);

        verify(commentsRepository).delete(existing);
    }

    @Test
    void rejectsChangingAnotherUsersComment() {
        authenticateCreator();
        when(commentsRepository.findById(5L))
                .thenReturn(Optional.of(comment(5L, 14, 8, "Not mine")));

        assertThatThrownBy(() -> commentsService.delete(5L, authentication))
                .isInstanceOf(CommentForbiddenException.class);

        verify(commentsRepository, never()).delete(any(CommentEntity.class));
    }

    @Test
    void rejectsReplacingAnotherUsersComment() {
        authenticateCreator();
        when(commentsRepository.findById(5L))
                .thenReturn(Optional.of(comment(5L, 14, 8, "Not mine")));

        assertThatThrownBy(() -> commentsService.replace(
                5L, new CommentTextRequest("Changed by someone else"), authentication))
                .isInstanceOf(CommentForbiddenException.class);

        verify(commentsRepository, never()).save(any(CommentEntity.class));
    }

    @Test
    void rejectsInvalidIdsWithoutCallingRepository() {
        assertThatThrownBy(() -> commentsService.getForDuck(0))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("duck_id");
        assertThatThrownBy(() -> commentsService.getById(-1L))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("comment_id");

        verify(commentsRepository, never()).findAllByDuckIdOrderByIdAsc(any());
        verify(commentsRepository, never()).findById(any());
    }

    @Test
    void rejectsMissingOrInvalidCreateRequest() {
        when(userService.requireUser(authentication)).thenReturn(mock(User.class));
        when(duckRepository.existsById(8)).thenReturn(true);
        assertThatThrownBy(() -> commentsService.create(8, null, authentication))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("comment");
        assertThatThrownBy(() -> commentsService.create(
                8, new CreateCommentRequest(" "), authentication))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("comment");

        verify(commentsRepository, never()).save(any());
    }

    @Test
    void rejectsBlankAndOverlongCommentText() {
        when(userService.requireUser(authentication)).thenReturn(mock(User.class));
        when(duckRepository.existsById(8)).thenReturn(true);
        assertThatThrownBy(() -> commentsService.create(
                8, new CreateCommentRequest("  "), authentication))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("must not be blank");
        assertThatThrownBy(() -> commentsService.create(
                8, new CreateCommentRequest("x".repeat(501)), authentication))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("500");

        verify(commentsRepository, never()).save(any());
    }

    @Test
    void throwsWhenCommentDoesNotExist() {
        when(commentsRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> commentsService.getById(77L))
                .isInstanceOf(CommentNotFoundException.class);
    }

    private CommentEntity comment(Long id, Integer userId, Integer duckId, String text) {
        CommentEntity entity = new CommentEntity(userId, duckId, text);
        entity.setId(id);
        return entity;
    }

    private void authenticateCreator() {
        User author = mock(User.class);
        when(author.getUserId()).thenReturn(12L);
        when(userService.requireUser(authentication)).thenReturn(author);
    }
}
