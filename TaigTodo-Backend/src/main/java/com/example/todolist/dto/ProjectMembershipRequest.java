package com.example.todolist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record ProjectMembershipRequest(
        @NotNull @Size(max = 1000) Set<@NotBlank @Size(max = 100) String> projectNames) {
}
