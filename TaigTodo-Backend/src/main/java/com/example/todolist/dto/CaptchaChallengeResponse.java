package com.example.todolist.dto;

import java.time.Instant;

public record CaptchaChallengeResponse(String challengeId, String question, Instant expiresAt) {
}
