package com.example.todolist.repository;

import com.example.todolist.model.WorkspaceRole;
import java.util.List;
import java.util.Optional;

public interface WorkspaceRoleRepository extends StoreRepository<WorkspaceRole> {
    List<WorkspaceRole> findByTenantIdOrderByNameAsc(String tenantId);
    Optional<WorkspaceRole> findByTenantIdAndName(String tenantId, String name);
    long countByTenantIdAndName(String tenantId, String name);
}
