package org.example.backend.comments.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.example.backend.comments.model.CommentEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CommentsRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("ratemyduck")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private CommentsRepository commentsRepository;

    @BeforeEach
    void clearRepository() {
        commentsRepository.deleteAll();
    }

    @Test
    void persistsAndLoadsCommentById() {
        CommentEntity saved = commentsRepository.save(new CommentEntity(12, 8, "Nice duck"));
        Long savedId = saved.getId();

        assertThat(savedId).isNotNull();
        CommentEntity loaded = commentsRepository.findById(savedId).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(savedId);
        assertThat(loaded.getUserId()).isEqualTo(12);
        assertThat(loaded.getDuckId()).isEqualTo(8);
        assertThat(loaded.getComment()).isEqualTo("Nice duck");
    }

    @Test
    void returnsCommentsForDuckInAscendingIdOrder() {
        CommentEntity first = commentsRepository.save(new CommentEntity(12, 8, "First"));
        CommentEntity second = commentsRepository.save(new CommentEntity(14, 8, "Second"));
        commentsRepository.save(new CommentEntity(15, 9, "Other duck"));

        List<CommentEntity> comments = commentsRepository.findAllByDuckIdOrderByIdAsc(8);

        assertThat(comments).extracting(CommentEntity::getId)
                .containsExactly(first.getId(), second.getId());
    }
}
