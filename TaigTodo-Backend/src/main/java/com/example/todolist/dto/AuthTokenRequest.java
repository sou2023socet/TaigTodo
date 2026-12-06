package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;

public record AuthTokenRequest(@NotBlank String token) {
}
