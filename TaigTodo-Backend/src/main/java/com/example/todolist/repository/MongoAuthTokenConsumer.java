package com.example.todolist.repository;

import com.example.todolist.model.AuthToken;
import com.example.todolist.model.AuthTokenType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
@ConditionalOnProperty(name = "app.database.type", havingValue = "mongodb", matchIfMissing = true)
public class MongoAuthTokenConsumer implements AuthTokenConsumer {
    private final MongoTemplate mongoTemplate;

    public MongoAuthTokenConsumer(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Optional<AuthToken> consume(String id, AuthTokenType type, String tokenHash, Instant expiresAfter) {
        return Optional.ofNullable(mongoTemplate.findAndRemove(
                query(id, type, tokenHash, expiresAfter), AuthToken.class));
    }

    @Override
    public Optional<AuthToken> consume(AuthTokenType type, String tokenHash, Instant expiresAfter) {
        return Optional.ofNullable(mongoTemplate.findAndRemove(
                query(null, type, tokenHash, expiresAfter), AuthToken.class));
    }

    private Query query(String id, AuthTokenType type, String tokenHash, Instant expiresAfter) {
        Criteria criteria = Criteria.where("type").is(type)
                .and("tokenHash").is(tokenHash)
                .and("expiresAt").gt(expiresAfter);
        if (id != null) {
            criteria.and("_id").is(id);
        }
        return Query.query(criteria);
    }
}
