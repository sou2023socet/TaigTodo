package com.example.todolist.repository;

import com.example.todolist.model.Todo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface TodoRepository extends StoreRepository<Todo> {
    Page<Todo> findByTenantId(String tenantId, Pageable pageable);
    List<Todo> findByTenantId(String tenantId);
    Optional<Todo> findByIdAndTenantId(String id, String tenantId);
    Page<Todo> findByTenantIdAndSection(String tenantId, String section, Pageable pageable);
    long countByTenantIdAndSection(String tenantId, String section);
    long countByTenantIdAndSectionAndStatus(String tenantId, String section, String status);
    boolean existsByTenantIdAndStatus(String tenantId, String status);
    long deleteByTenantIdAndSection(String tenantId, String section);
}
