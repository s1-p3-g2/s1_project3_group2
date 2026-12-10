package org.example.backend.comments;

public record CommentResponse(
        Long commentId,
        Integer userId,
        Integer duckId,
        String comment) {

    public static CommentResponse from(CommentEntity entity) {
        return new CommentResponse(
                entity.getId(), entity.getUserId(), entity.getDuckId(), entity.getComment());
    }
}
