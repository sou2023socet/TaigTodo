package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.WorkflowStatusRequest;
import com.example.todolist.dto.WorkflowStatusResponse;
import com.example.todolist.model.Permission;
import com.example.todolist.model.WorkflowStatus;
import com.example.todolist.security.UserPrincipal;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.WorkflowStatusService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/team/settings/statuses")
public class WorkflowStatusController {
    private final WorkflowStatusService statusService;
    private final AuthService authService;

    public WorkflowStatusController(WorkflowStatusService statusService, AuthService authService) {
        this.statusService = statusService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkflowStatusResponse>>> list(Authentication authentication) {
        String tenantId = tenantId(authentication);
        return ResponseEntity.ok(ApiResponse.success(statusService.list(tenantId).stream().map(this::response).toList(), "Ticket statuses retrieved"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WorkflowStatusResponse>> create(
            @Valid @RequestBody WorkflowStatusRequest request, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.MANAGE_STATUSES)) {
            return forbidden();
        }
        try {
            WorkflowStatus created = statusService.create(tenantId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response(created), "Ticket status created"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @PutMapping("/{key}")
    public ResponseEntity<ApiResponse<WorkflowStatusResponse>> update(
            @PathVariable String key,
            @Valid @RequestBody WorkflowStatusRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.MANAGE_STATUSES)) {
            return forbidden();
        }
        try {
            return ResponseEntity.ok(ApiResponse.success(response(statusService.update(tenantId, key, request)), "Ticket status updated"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @DeleteMapping("/{key}")
    public ResponseEntity<ApiResponse<Object>> delete(@PathVariable String key, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.MANAGE_STATUSES)) {
            return forbidden();
        }
        try {
            statusService.delete(tenantId, key);
            return ResponseEntity.ok(ApiResponse.success(null, "Ticket status deleted"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    private WorkflowStatusResponse response(WorkflowStatus status) {
        return new WorkflowStatusResponse(status.getKey(), status.getLabel(), status.getColor(), status.getPosition(), status.isCompleted());
    }

    private String tenantId(Authentication authentication) {
        if (authentication.getPrincipal() instanceof UserPrincipal principal) return principal.getTenantId();
        return authService.findByUsername(authentication.getName()).getTenantId();
    }

    private <T> ResponseEntity<ApiResponse<T>> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(403, "You do not have permission to manage ticket statuses", null, Instant.now().toString()));
    }

    private <T> ResponseEntity<ApiResponse<T>> badRequest(String message) {
        return ResponseEntity.badRequest().body(ApiResponse.error(400, message, null, Instant.now().toString()));
    }
}
