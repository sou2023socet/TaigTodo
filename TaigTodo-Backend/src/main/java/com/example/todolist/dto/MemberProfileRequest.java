package com.example.todolist.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MemberProfileRequest(
        @NotBlank @Size(min = 3, max = 100) String username,
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Email @Size(max = 254) String emailAddress,
        @Size(min = 8, max = 128) String temporaryPassword) {
}
