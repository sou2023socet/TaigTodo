package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record WorkflowStatusRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,39}") String key,
        @NotBlank @Size(max = 60) String label,
        @NotBlank @Pattern(regexp = "#[0-9A-Fa-f]{6}") String color,
        int position,
        boolean completed) {
}
