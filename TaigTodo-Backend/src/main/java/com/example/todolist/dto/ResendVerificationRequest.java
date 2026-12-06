package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResendVerificationRequest(
        @NotBlank @Size(max = 254) String usernameOrEmail,
        @NotBlank @Size(min = 3, max = 100) String tenantId) {
}
