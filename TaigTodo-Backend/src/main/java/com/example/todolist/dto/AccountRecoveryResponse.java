package com.example.todolist.dto;

public record AccountRecoveryResponse(String challengeId, String username, String recoveryToken) {
}
