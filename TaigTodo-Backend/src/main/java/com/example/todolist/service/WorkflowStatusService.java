package com.example.todolist.service;

import com.example.todolist.dto.WorkflowStatusRequest;
import com.example.todolist.model.Status;
import com.example.todolist.model.WorkflowStatus;
import com.example.todolist.repository.TodoRepository;
import com.example.todolist.repository.WorkflowStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class WorkflowStatusService {
    private static final List<String> COLORS = List.of(
            "#64748B", "#3B82F6", "#F59E0B", "#8B5CF6", "#14B8A6",
            "#F97316", "#22C55E", "#EF4444", "#06B6D4", "#A855F7");

    private final WorkflowStatusRepository statusRepository;
    private final TodoRepository todoRepository;

    public WorkflowStatusService(WorkflowStatusRepository statusRepository, TodoRepository todoRepository) {
        this.statusRepository = statusRepository;
        this.todoRepository = todoRepository;
    }

    public List<WorkflowStatus> list(String tenantId) {
        ensureDefaults(tenantId);
        return statusRepository.findByTenantIdOrderByPositionAsc(tenantId);
    }

    public WorkflowStatus requireStatus(String tenantId, String key) {
        return list(tenantId).stream().filter(status -> status.getKey().equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown ticket status"));
    }

    public WorkflowStatus create(String tenantId, WorkflowStatusRequest request) {
        validateKey(request.key());
        if (statusRepository.findByTenantIdAndKey(tenantId, request.key()).isPresent()) {
            throw new IllegalArgumentException("This status already exists");
        }
        return statusRepository.save(fromRequest(tenantId, request));
    }

    public WorkflowStatus update(String tenantId, String key, WorkflowStatusRequest request) {
        if (!key.equals(request.key())) {
            throw new IllegalArgumentException("A status key cannot be changed after creation");
        }
        WorkflowStatus status = requireStatus(tenantId, key);
        apply(status, request);
        return statusRepository.save(status);
    }

    public void delete(String tenantId, String key) {
        requireStatus(tenantId, key);
        if (todoRepository.existsByTenantIdAndStatus(tenantId, key)) {
            throw new IllegalArgumentException("Move tickets to another status before deleting this status");
        }
        if (list(tenantId).size() <= 1) {
            throw new IllegalArgumentException("A workspace must keep at least one status");
        }
        statusRepository.deleteByTenantIdAndKey(tenantId, key);
    }

    private void ensureDefaults(String tenantId) {
        if (!statusRepository.findByTenantIdOrderByPositionAsc(tenantId).isEmpty()) return;
        Status[] defaults = Status.values();
        for (int i = 0; i < defaults.length; i++) {
            WorkflowStatus status = new WorkflowStatus();
            status.setTenantId(tenantId);
            status.setKey(defaults[i].name());
            status.setLabel(defaults[i].name().replace('_', ' '));
            status.setColor(COLORS.get(i % COLORS.size()));
            status.setPosition(i);
            status.setCompleted(defaults[i] == Status.COMPLETED || defaults[i] == Status.CLOSED);
            statusRepository.save(status);
        }
    }

    private WorkflowStatus fromRequest(String tenantId, WorkflowStatusRequest request) {
        WorkflowStatus status = new WorkflowStatus();
        status.setTenantId(tenantId);
        apply(status, request);
        return status;
    }

    private void apply(WorkflowStatus status, WorkflowStatusRequest request) {
        validateKey(request.key());
        status.setLabel(request.label().trim());
        status.setColor(request.color().toUpperCase());
        status.setPosition(Math.max(0, request.position()));
        status.setCompleted(request.completed());
    }

    private void validateKey(String key) {
        if (key == null || !key.matches("[A-Z][A-Z0-9_]{1,39}")) {
            throw new IllegalArgumentException("Status key must use uppercase letters, numbers, or underscores");
        }
    }
}
