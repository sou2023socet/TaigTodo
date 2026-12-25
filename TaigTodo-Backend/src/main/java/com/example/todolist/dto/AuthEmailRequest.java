package com.example.todolist.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthEmailRequest(
        @NotBlank @Email @Size(max = 254) String emailAddress,
        @NotBlank @Size(min = 3, max = 100) String tenantId,
        String captchaToken) {
}
