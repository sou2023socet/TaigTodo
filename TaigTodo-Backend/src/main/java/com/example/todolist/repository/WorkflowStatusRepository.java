package com.example.todolist.repository;

import com.example.todolist.model.WorkflowStatus;
import java.util.List;
import java.util.Optional;

public interface WorkflowStatusRepository extends StoreRepository<WorkflowStatus> {
    List<WorkflowStatus> findByTenantIdOrderByPositionAsc(String tenantId);
    Optional<WorkflowStatus> findByTenantIdAndKey(String tenantId, String key);
    void deleteByTenantIdAndKey(String tenantId, String key);
}
