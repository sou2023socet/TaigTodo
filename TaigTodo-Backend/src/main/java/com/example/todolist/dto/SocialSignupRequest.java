package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SocialSignupRequest(
        @NotBlank @Size(min = 32, max = 128) String signupToken,
        @NotBlank @Size(min = 3, max = 100) String username,
        @NotBlank @Size(min = 3, max = 100) String tenantId,
        @NotBlank @Size(min = 8, max = 128)
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$",
                message = "Password must include uppercase, lowercase, a number, and a special character")
        String password,
        @NotBlank @Size(max = 500) String captchaToken) {
}
