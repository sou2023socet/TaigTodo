package com.example.todolist.repository;

import com.example.todolist.model.AuthToken;
import com.example.todolist.model.AuthTokenType;

import java.time.Instant;
import java.util.Optional;

public interface AuthTokenConsumer {
    Optional<AuthToken> consume(String id, AuthTokenType type, String tokenHash, Instant expiresAfter);
    Optional<AuthToken> consume(AuthTokenType type, String tokenHash, Instant expiresAfter);
}
