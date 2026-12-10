package org.example.backend.duck;

public record PostDuckResponse(
        String name,
        String imageLink,
        String description,
        int creatorId,
        int duckId) {
}
