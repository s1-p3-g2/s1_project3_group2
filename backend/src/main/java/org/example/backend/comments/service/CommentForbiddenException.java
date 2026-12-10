package org.example.backend.comments.service;

import java.io.Serial;

public class CommentForbiddenException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public CommentForbiddenException() {
        super("You can only change or delete your own comments");
    }
}