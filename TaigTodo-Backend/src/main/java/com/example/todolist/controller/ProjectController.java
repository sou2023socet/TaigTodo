package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.BacklogTicketResponse;
import com.example.todolist.dto.PageResponse;
import com.example.todolist.dto.ProjectSettingsRequest;
import com.example.todolist.dto.ProjectSettingsResponse;
import com.example.todolist.dto.ProjectListResponse;
import com.example.todolist.dto.ProjectSummaryResponse;
import com.example.todolist.model.Permission;
import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;
import com.example.todolist.model.UserAccount;
import com.example.todolist.security.UserPrincipal;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.ProjectService;
import com.example.todolist.service.TodoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projectService;
    private final TodoService todoService;
    private final AuthService authService;

    public ProjectController(ProjectService projectService, TodoService todoService, AuthService authService) {
        this.projectService = projectService;
        this.todoService = todoService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ProjectListResponse>> listProjects(Authentication authentication) {
        String tenantId = tenantId(authentication);
        List<ProjectSummaryResponse> projects = projectService.listProjects(tenantId, authentication.getName());
        ProjectListResponse response = new ProjectListResponse(
                projects,
                projectService.canManage(authentication.getName(), tenantId));
        return ResponseEntity.ok(ApiResponse.success(response, "Projects retrieved successfully"));
    }

    @GetMapping("/{projectName}/backlog")
    public ResponseEntity<ApiResponse<PageResponse<BacklogTicketResponse>>> getBacklog(
            @PathVariable String projectName,
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) TicketType ticketType,
            @RequestParam(required = false) String search) {
        String tenantId = tenantId(authentication);
        try {
            projectService.requireProject(projectName, tenantId, authentication.getName());
            int boundedPage = Math.max(page, 0);
            int boundedSize = Math.max(1, Math.min(size, 100));
            Page<BacklogTicketResponse> tickets = todoService.searchTodos(
                            tenantId,
                            projectName,
                            status,
                            priority,
                            ticketType,
                            null,
                            search,
                            PageRequest.of(boundedPage, boundedSize, Sort.by(Sort.Direction.DESC, "createdAt")))
                    .map(todo -> new BacklogTicketResponse(
                            todo.getId(),
                            todo.getTopic(),
                            todo.getStatus(),
                            todo.getPriority(),
                            todo.getTicketType(),
                            todo.getAssigneeUsername(),
                            todo.getCreatedAt()));
            PageResponse<BacklogTicketResponse> response = new PageResponse<>(
                    tickets.getContent(),
                    tickets.getNumber(),
                    tickets.getSize(),
                    tickets.getTotalElements(),
                    tickets.getTotalPages(),
                    tickets.isLast());
            return ResponseEntity.ok(ApiResponse.success(response, "Project backlog retrieved successfully"));
        } catch (IllegalArgumentException ex) {
            return notFound(ex.getMessage());
        }
    }

    @GetMapping("/{projectName}/settings")
    public ResponseEntity<ApiResponse<ProjectSettingsResponse>> getSettings(
            @PathVariable String projectName, Authentication authentication) {
        try {
            return ResponseEntity.ok(ApiResponse.success(
                    projectService.getSettings(projectName, tenantId(authentication), authentication.getName()),
                    "Project settings retrieved successfully"));
        } catch (IllegalArgumentException ex) {
            return notFound(ex.getMessage());
        }
    }

    @PutMapping("/{projectName}/settings")
    public ResponseEntity<ApiResponse<ProjectSettingsResponse>> updateSettings(
            @PathVariable String projectName,
            @Valid @RequestBody ProjectSettingsRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.ADD_SECTION)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to manage projects", null, Instant.now().toString()));
        }

        try {
            ProjectSettingsResponse response = projectService.updateSettings(
                    projectName, request, tenantId, authentication.getName());
            return ResponseEntity.ok(ApiResponse.success(response, "Project settings updated successfully"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(400, ex.getMessage(), null, Instant.now().toString()));
        }
    }

    @DeleteMapping("/{projectName}")
    public ResponseEntity<ApiResponse<Object>> archiveProject(
            @PathVariable String projectName, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.DELETE_PROJECT)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to archive projects", null, Instant.now().toString()));
        }
        try {
            projectService.archiveProject(projectName, tenantId, authentication.getName());
            return ResponseEntity.ok(ApiResponse.success(null, "Project archived; its tickets were preserved"));
        } catch (IllegalArgumentException ex) {
            return notFound(ex.getMessage());
        }
    }

    private String tenantId(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal userPrincipal) {
            return userPrincipal.getTenantId();
        }
        UserAccount user = authService.findByUsername(authentication.getName());
        return user.getTenantId();
    }

    private <T> ResponseEntity<ApiResponse<T>> notFound(String message) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(404, message, null, Instant.now().toString()));
    }
}
