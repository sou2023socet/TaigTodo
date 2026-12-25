package com.example.todolist.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountRecoveryRequest(
        @NotBlank @Email @Size(max = 254) String emailAddress,
        @NotBlank @Size(max = 500) String captchaToken) {
}
