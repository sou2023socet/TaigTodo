package com.example.todolist.dto;

import com.example.todolist.model.AccountStatus;

public record UserProfileResponse(
        String username,
        String name,
        String emailAddress,
        String role,
        AccountStatus accountStatus,
        String avatarUrl) {
}
