package org.example.backend.comments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.backend.comments.dto.CommentTextRequest;
import org.example.backend.comments.dto.CreateCommentRequest;
import org.example.backend.comments.model.CommentEntity;
import org.example.backend.comments.repository.CommentsRepository;
import org.example.backend.comments.service.CommentNotFoundException;
import org.example.backend.comments.service.CommentsService;
import org.example.backend.comments.service.InvalidCommentException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class CommentServiceTest {

    @Mock
    private CommentsRepository commentsRepository;

    @InjectMocks
    private CommentsService commentsService;

    @Test
    void returnsCommentsForDuckInRepositoryOrder() {
        when(commentsRepository.findAllByDuckIdOrderByIdAsc(8))
                .thenReturn(List.of(comment(2, 12, 8, "Second"), comment(5, 14, 8, "Fifth")));

        var results = commentsService.getForDuck(8);

        assertThat(results).extracting("commentId").containsExactly(2, 5);
        assertThat(results).extracting("comment").containsExactly("Second", "Fifth");
        verify(commentsRepository).findAllByDuckIdOrderByIdAsc(8);
    }

    @Test
    void returnsCommentById() {
        when(commentsRepository.findById(5)).thenReturn(Optional.of(comment(5, 12, 8, "Nice")));

        var result = commentsService.getById(5);

        assertThat(result.commentId()).isEqualTo(5);
        assertThat(result.userId()).isEqualTo(12);
        assertThat(result.duckId()).isEqualTo(8);
        assertThat(result.comment()).isEqualTo("Nice");
    }

    @Test
    void createsCommentAndTrimsItsText() {
        when(commentsRepository.save(any(CommentEntity.class))).thenAnswer(invocation -> {
            CommentEntity entity = invocation.getArgument(0);
            entity.setId(21);
            return entity;
        });

        var result = commentsService.create(8, new CreateCommentRequest(12, "  Nice duck  "));

        assertThat(result.commentId()).isEqualTo(21);
        assertThat(result.userId()).isEqualTo(12);
        assertThat(result.duckId()).isEqualTo(8);
        assertThat(result.comment()).isEqualTo("Nice duck");
    }

    @Test
    void replacesCommentTextAndTrimsIt() {
        CommentEntity existing = comment(5, 12, 8, "Original");
        when(commentsRepository.findById(5)).thenReturn(Optional.of(existing));
        when(commentsRepository.save(existing)).thenReturn(existing);

        var result = commentsService.replace(5, new CommentTextRequest("  Updated  "));

        assertThat(result.comment()).isEqualTo("Updated");
        verify(commentsRepository).save(existing);
    }

    @Test
    void patchesCommentText() {
        CommentEntity existing = comment(5, 12, 8, "Original");
        when(commentsRepository.findById(5)).thenReturn(Optional.of(existing));
        when(commentsRepository.save(existing)).thenReturn(existing);

        var result = commentsService.patch(5, new CommentTextRequest("Patched"));

        assertThat(result.comment()).isEqualTo("Patched");
        verify(commentsRepository).save(existing);
    }

    @Test
    void deletesExistingComment() {
        CommentEntity existing = comment(5, 12, 8, "Original");
        when(commentsRepository.findById(5)).thenReturn(Optional.of(existing));

        commentsService.delete(5);

        verify(commentsRepository).delete(existing);
    }

    @Test
    void rejectsInvalidIdsWithoutCallingRepository() {
        assertThatThrownBy(() -> commentsService.getForDuck(0))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("duck_id");
        assertThatThrownBy(() -> commentsService.getById(-1))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("comment_id");

        verify(commentsRepository, never()).findAllByDuckIdOrderByIdAsc(any());
        verify(commentsRepository, never()).findById(any());
    }

    @Test
    void rejectsMissingOrInvalidCreateRequest() {
        assertThatThrownBy(() -> commentsService.create(8, null))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("user_id");
        assertThatThrownBy(() -> commentsService.create(8, new CreateCommentRequest(0, "Hello")))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("user_id");

        verify(commentsRepository, never()).save(any());
    }

    @Test
    void rejectsBlankAndOverlongCommentText() {
        assertThatThrownBy(() -> commentsService.create(8, new CreateCommentRequest(12, "  ")))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("must not be blank");
        assertThatThrownBy(() -> commentsService.create(
                8, new CreateCommentRequest(12, "x".repeat(501))))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessageContaining("500");

        verify(commentsRepository, never()).save(any());
    }

    @Test
    void throwsWhenCommentDoesNotExist() {
        when(commentsRepository.findById(77)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> commentsService.getById(77))
                .isInstanceOf(CommentNotFoundException.class);
    }

    private CommentEntity comment(Integer id, Integer userId, Integer duckId, String text) {
        CommentEntity entity = new CommentEntity(userId, duckId, text);
        entity.setId(id);
        return entity;
    }
}

