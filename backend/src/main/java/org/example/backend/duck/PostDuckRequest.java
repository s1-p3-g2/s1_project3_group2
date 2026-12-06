package org.example.backend.duck;

/**
   * How you would request a duck.
   *
   */
public record PostDuckRequest(
    String name,
    String imageLink,
    String description,
    int creatorId
) {}
