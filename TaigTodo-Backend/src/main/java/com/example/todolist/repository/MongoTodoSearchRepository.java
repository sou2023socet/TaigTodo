package com.example.todolist.repository;

import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;
import com.example.todolist.model.Todo;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.regex.Pattern;

@Repository
@ConditionalOnProperty(name = "app.database.type", havingValue = "mongodb", matchIfMissing = true)
public class MongoTodoSearchRepository implements TodoSearchRepository {
    private final MongoTemplate mongoTemplate;

    public MongoTodoSearchRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Todo> search(
            String tenantId,
            String section,
            String status,
            Priority priority,
            TicketType ticketType,
            String assignee,
            String search,
            Pageable pageable,
            List<String> allowedSections) {
        Query query = new Query().with(pageable);
        query.addCriteria(Criteria.where("tenantId").is(tenantId));
        if (section != null && !section.isBlank()) {
            query.addCriteria(Criteria.where("section").is(section));
        }
        if (allowedSections != null) {
            query.addCriteria(Criteria.where("section").in(allowedSections));
        }
        if (status != null) {
            query.addCriteria(Criteria.where("status").is(status));
        }
        if (priority != null) {
            query.addCriteria(Criteria.where("priority").is(priority));
        }
        if (ticketType != null) {
            query.addCriteria(Criteria.where("ticketType").is(ticketType));
        }
        if (assignee != null && !assignee.isBlank()) {
            query.addCriteria(Criteria.where("assigneeUsername").is(assignee));
        }
        if (search != null && !search.isBlank()) {
            String safeSearch = Pattern.quote(search.trim());
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("topic").regex(safeSearch, "i"),
                    Criteria.where("summaryPoints").regex(safeSearch, "i")));
        }

        long total = mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Todo.class);
        return new PageImpl<>(mongoTemplate.find(query, Todo.class), pageable, total);
    }
}
