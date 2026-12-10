package org.example.backend.duck;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PostDuckResponse(
        @JsonProperty("name") String name,
        @JsonProperty("image_link") String imageLink,
        @JsonProperty("description") String description,
        @JsonProperty("creator_id") int creatorId,
        @JsonProperty("duck_id") int duckId) {
}