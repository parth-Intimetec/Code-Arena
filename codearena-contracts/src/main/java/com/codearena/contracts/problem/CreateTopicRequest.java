package com.codearena.contracts.problem;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTopicRequest(
        @NotBlank(message = "Topic code is required")
                @Size(min = 2, max = 64, message = "Topic code must be 2 to 64 characters")
                @Pattern(
                        regexp = "^[A-Za-z0-9_-]+$",
                        message =
                                "Topic code may contain letters, digits, hyphens, and underscores")
                String code,
        @NotBlank(message = "Topic name is required")
                @Size(max = 80, message = "Topic name must not exceed 80 characters")
                String name,
        @NotBlank(message = "Topic description is required")
                @Size(max = 255, message = "Topic description must not exceed 255 characters")
                String description) {}
