package com.example.todolist.repository;

import com.example.todolist.model.AuthToken;
import com.example.todolist.model.AuthTokenType;
import com.example.todolist.config.RelationalDatabaseCondition;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@Conditional(RelationalDatabaseCondition.class)
public class JpaAuthTokenConsumer implements AuthTokenConsumer {
    private final EntityManager entityManager;

    public JpaAuthTokenConsumer(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public Optional<AuthToken> consume(String id, AuthTokenType type, String tokenHash, Instant expiresAfter) {
        return consumeMatchingToken(id, type, tokenHash, expiresAfter);
    }

    @Override
    @Transactional
    public Optional<AuthToken> consume(AuthTokenType type, String tokenHash, Instant expiresAfter) {
        return consumeMatchingToken(null, type, tokenHash, expiresAfter);
    }

    private Optional<AuthToken> consumeMatchingToken(
            String id, AuthTokenType type, String tokenHash, Instant expiresAfter) {
        String queryString = "select token from AuthToken token "
                + "where token.type = :type and token.tokenHash = :tokenHash "
                + "and token.expiresAt > :expiresAfter "
                + (id == null ? "" : "and token.id = :id ");
        var query = entityManager.createQuery(queryString, AuthToken.class)
                .setParameter("type", type)
                .setParameter("tokenHash", tokenHash)
                .setParameter("expiresAfter", expiresAfter)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .setMaxResults(1);
        if (id != null) {
            query.setParameter("id", id);
        }
        List<AuthToken> tokens = query.getResultList();
        if (tokens.isEmpty()) {
            return Optional.empty();
        }
        AuthToken token = tokens.get(0);
        entityManager.remove(token);
        return Optional.of(token);
    }
}
