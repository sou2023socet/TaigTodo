package com.example.todolist.repository;

import com.example.todolist.model.AuthToken;
import com.example.todolist.model.AuthTokenType;
import java.util.Optional;

public interface AuthTokenRepository extends StoreRepository<AuthToken> {
    void deleteByTypeAndTokenHash(AuthTokenType type, String tokenHash);
    void deleteByUsernameAndTenantIdAndType(String username, String tenantId, AuthTokenType type);
    Optional<AuthToken> findFirstByUsernameAndTenantIdAndTypeOrderByCreatedAtDesc(
            String username, String tenantId, AuthTokenType type);
    Optional<AuthToken> findFirstByEmailAddressAndTypeOrderByCreatedAtDesc(
            String emailAddress, AuthTokenType type);
}
