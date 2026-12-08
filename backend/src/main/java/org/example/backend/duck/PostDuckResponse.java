package org.example.backend.duck;

/**
   * The retrieved information from posting a duck.
   *
   */
public record PostDuckResponse(
    String name,
    String imageLink,
    String description,
    int creatorId,
    int duckId
) {}