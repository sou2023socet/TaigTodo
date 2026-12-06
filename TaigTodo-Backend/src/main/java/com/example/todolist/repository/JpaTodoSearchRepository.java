package com.example.todolist.repository;

import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;
import com.example.todolist.model.Todo;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.context.annotation.Conditional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Repository
@Conditional(com.example.todolist.config.RelationalDatabaseCondition.class)
public class JpaTodoSearchRepository implements TodoSearchRepository {
    private final EntityManager entityManager;

    public JpaTodoSearchRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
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
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery<Todo> query = builder.createQuery(Todo.class);
        Root<Todo> todo = query.from(Todo.class);
        query.select(todo).where(predicates(builder, todo, tenantId, section, status,
                priority, ticketType, assignee, search, allowedSections));
        if (pageable.getSort().isSorted()) {
            List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();
            for (Sort.Order order : pageable.getSort()) {
                orders.add(order.isAscending()
                        ? builder.asc(todo.get(order.getProperty()))
                        : builder.desc(todo.get(order.getProperty())));
            }
            query.orderBy(orders);
        }

        TypedQuery<Todo> results = entityManager.createQuery(query);
        if (pageable.isPaged()) {
            results.setFirstResult(Math.toIntExact(pageable.getOffset()));
            results.setMaxResults(pageable.getPageSize());
        }

        CriteriaQuery<Long> countQuery = builder.createQuery(Long.class);
        Root<Todo> countRoot = countQuery.from(Todo.class);
        countQuery.select(builder.count(countRoot)).where(predicates(builder, countRoot, tenantId,
                section, status, priority, ticketType, assignee, search, allowedSections));
        return new PageImpl<>(results.getResultList(), pageable, entityManager.createQuery(countQuery).getSingleResult());
    }

    private Predicate[] predicates(
            CriteriaBuilder builder,
            Root<Todo> todo,
            String tenantId,
            String section,
            String status,
            Priority priority,
            TicketType ticketType,
            String assignee,
            String search,
            List<String> allowedSections) {
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(builder.equal(todo.get("tenantId"), tenantId));
        if (section != null && !section.isBlank()) {
            predicates.add(builder.equal(todo.get("section"), section));
        }
        if (allowedSections != null) {
            predicates.add(todo.get("section").in(allowedSections));
        }
        if (status != null) {
            predicates.add(builder.equal(todo.get("status"), status));
        }
        if (priority != null) {
            predicates.add(builder.equal(todo.get("priority"), priority));
        }
        if (ticketType != null) {
            predicates.add(builder.equal(todo.get("ticketType"), ticketType));
        }
        if (assignee != null && !assignee.isBlank()) {
            predicates.add(builder.equal(todo.get("assigneeUsername"), assignee));
        }
        if (search != null && !search.isBlank()) {
            String literal = search.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
            String pattern = "%" + literal + "%";
            predicates.add(builder.or(
                    builder.like(builder.lower(todo.get("topic")), pattern, '\\'),
                    builder.like(builder.lower(todo.get("summaryPoints")), pattern, '\\')));
        }
        return predicates.toArray(Predicate[]::new);
    }
}
