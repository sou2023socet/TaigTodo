package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SocialSignupContextRequest(
        @NotBlank @Size(min = 32, max = 128) String signupToken) {
}
