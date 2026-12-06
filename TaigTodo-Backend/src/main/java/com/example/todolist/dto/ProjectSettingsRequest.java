package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProjectSettingsRequest(
        @NotBlank(message = "Project name is required")
        @Size(max = 100, message = "Project name must be at most 100 characters")
        String name,
        @Size(max = 1000, message = "Project description must be at most 1000 characters")
        String description,
        @jakarta.validation.constraints.Pattern(regexp = "grid|rocket|book|compass|code|leaf|star|chart|heart|briefcase")
        String icon) {
}
