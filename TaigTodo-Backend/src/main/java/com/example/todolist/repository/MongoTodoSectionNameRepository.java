package com.example.todolist.repository;

import com.example.todolist.model.Todo;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@ConditionalOnProperty(name = "app.database.type", havingValue = "mongodb", matchIfMissing = true)
public class MongoTodoSectionNameRepository implements TodoSectionNameRepository {
    private final MongoTemplate mongoTemplate;

    public MongoTodoSectionNameRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public List<String> findDistinctSectionNames(String tenantId) {
        return mongoTemplate.findDistinct(
                Query.query(Criteria.where("tenantId").is(tenantId)),
                "section",
                Todo.class,
                String.class);
    }
}
