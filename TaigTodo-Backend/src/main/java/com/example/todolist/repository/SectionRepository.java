package com.example.todolist.repository;

import com.example.todolist.model.Section;
import java.util.List;
import java.util.Optional;

public interface SectionRepository extends StoreRepository<Section> {
    List<Section> findByTenantId(String tenantId);
    Optional<Section> findByTenantIdAndName(String tenantId, String name);
    void deleteByTenantIdAndName(String tenantId, String name);
}
