package org.example.backend.comments;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommentsRepository extends JpaRepository<CommentEntity, Long> {
    List<CommentEntity> findAllByDuckIdOrderByIdAsc(Integer duckId);
}
