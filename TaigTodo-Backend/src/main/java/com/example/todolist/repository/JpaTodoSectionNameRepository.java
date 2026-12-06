package com.example.todolist.repository;

import com.example.todolist.config.RelationalDatabaseCondition;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@Conditional(RelationalDatabaseCondition.class)
public class JpaTodoSectionNameRepository implements TodoSectionNameRepository {
    private final EntityManager entityManager;

    public JpaTodoSectionNameRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<String> findDistinctSectionNames(String tenantId) {
        return entityManager.createQuery(
                        "select distinct todo.section from Todo todo "
                                + "where todo.tenantId = :tenantId and todo.section is not null",
                        String.class)
                .setParameter("tenantId", tenantId)
                .getResultList();
    }
}
