package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.PageResponse;
import com.example.todolist.dto.SectionRequest;
import com.example.todolist.dto.SectionResponse;
import com.example.todolist.dto.TodoRequest;
import com.example.todolist.dto.StatusUpdateRequest;
import com.example.todolist.mapper.SectionMapper;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.Todo;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;
import com.example.todolist.model.Permission;
import com.example.todolist.security.UserPrincipal;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.ProjectAccessService;
import com.example.todolist.service.TodoService;
import com.example.todolist.service.WorkspaceRoleService;
import com.example.todolist.service.WorkflowStatusService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/todo")
public class TodoController {

    private static final Logger logger = LoggerFactory.getLogger(TodoController.class);

    private final TodoService todoService;
    private final AuthService authService;
    private final SectionMapper sectionMapper;
    private final WorkspaceRoleService workspaceRoleService;
    private final ProjectAccessService projectAccessService;

    public TodoController(TodoService todoService, AuthService authService, SectionMapper sectionMapper,
                          WorkspaceRoleService workspaceRoleService, ProjectAccessService projectAccessService) {
        this.todoService = todoService;
        this.authService = authService;
        this.sectionMapper = sectionMapper;
        this.workspaceRoleService = workspaceRoleService;
        this.projectAccessService = projectAccessService;
    }

    private String tenantIdFrom(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal userPrincipal) {
            return userPrincipal.getTenantId();
        }

        Object details = authentication.getDetails();
        if (details instanceof String tenantId && !tenantId.isBlank()) {
            return tenantId;
        }

        UserAccount user = authService.findByUsername(authentication.getName());
        return user.getTenantId();
    }

    // ========== TODO CRUD Endpoints ==========

    @GetMapping
    public ResponseEntity<ApiResponse<?>> getAllTodos(Authentication authentication,
        @PageableDefault(page = 0, size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam(defaultValue = "false") boolean array,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) Priority priority,
        @RequestParam(required = false) TicketType ticketType,
        @RequestParam(required = false) String assignee,
        @RequestParam(required = false) String search) {
        String tenantId = tenantIdFrom(authentication);
        logger.info("Retrieving todos for tenant: {} - Page: {}, Size: {}, Array format: {}", tenantId, pageable.getPageNumber(), pageable.getPageSize(), array);
        try {
            List<String> accessibleProjects =
                    projectAccessService.listAccessibleProjectNames(tenantId, authentication.getName());
            var todoPage = todoService.searchTodos(
                    tenantId, null, status, priority, ticketType, assignee, search, pageable, accessibleProjects);
            logger.debug("Retrieved {} todos for tenant: {}", todoPage.getTotalElements(), tenantId);
            if (array) {
                return ResponseEntity.ok(ApiResponse.success(todoPage.getContent(), "Todos retrieved successfully"));
            }
            var response = new PageResponse<>(todoPage.getContent(), todoPage.getNumber(), todoPage.getSize(), todoPage.getTotalElements(), todoPage.getTotalPages(), todoPage.isLast());
            return ResponseEntity.ok(ApiResponse.success(response, "Todos retrieved successfully"));
        } catch (Exception e) {
            logger.error("Error retrieving todos for tenant: {}", tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving todos: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Todo>> getTodoById(@PathVariable String id, Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        logger.info("Retrieving todo with ID: {} for tenant: {}", id, tenantId);
        try {
            Todo todo = todoService.getTodoById(id, tenantId);
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), todo.getSection())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Todo not found for tenant", null, java.time.Instant.now().toString()));
            }
            logger.debug("Retrieved todo: {} - {}", todo.getId(), todo.getTopic());
            return ResponseEntity.ok(ApiResponse.success(todo, "Todo retrieved successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Todo not found: {} for tenant: {}", id, tenantId);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error retrieving todo: {} for tenant: {}", id, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving todo: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Todo>> createTodo(@Valid @RequestBody TodoRequest request, Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        UserAccount actor = authService.findByUsernameOrEmailAndTenantId(authentication.getName(), tenantId);
        if (!authService.hasPermission(actor, Permission.CREATE_TICKET)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to create tickets", null, java.time.Instant.now().toString()));
        }
        logger.info("Creating new todo for tenant: {} - Topic: {}", tenantId, request.getTopic());
        try {
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), request.getSection())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Project not found", null, java.time.Instant.now().toString()));
            }
            if (!workspaceRoleService.canCreateAtStatus(actor, request.getStatus())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, "You do not have permission to create tickets in this status", null, java.time.Instant.now().toString()));
            }
            if (request.getAssigneeUsername() != null && !request.getAssigneeUsername().isBlank()) {
                UserAccount assignee;
                try {
                    assignee = authService.findByUsernameOrEmailAndTenantId(
                            request.getAssigneeUsername().trim(), tenantId);
                } catch (IllegalArgumentException ex) {
                    return ResponseEntity.badRequest()
                            .body(ApiResponse.error(400, "Assignee is not available for this project", null, java.time.Instant.now().toString()));
                }
                if (assignee.getAccountStatus() != AccountStatus.ACTIVE
                        || !projectAccessService.canAccessProject(tenantId, assignee.getUsername(), request.getSection())) {
                    return ResponseEntity.badRequest()
                            .body(ApiResponse.error(400, "Assignee is not available for this project", null, java.time.Instant.now().toString()));
                }
                request.setAssigneeUsername(assignee.getUsername());
            }
            Todo createdTodo = todoService.createTodo(request, tenantId, authentication.getName());
            logger.info("Todo created successfully with ID: {} for tenant: {}", createdTodo.getId(), tenantId);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(createdTodo, "Todo created successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid todo request: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error creating todo for tenant: {}", tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error creating todo: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Todo>> updateTodo(@PathVariable String id, @Valid @RequestBody TodoRequest request, Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        UserAccount actor = authService.findByUsernameOrEmailAndTenantId(authentication.getName(), tenantId);
        if (!authService.hasPermission(actor.getUsername(), tenantId, Permission.EDIT_TICKET)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to edit tickets", null, java.time.Instant.now().toString()));
        }
        logger.info("Updating todo with ID: {} for tenant: {} - New topic: {}", id, tenantId, request.getTopic());
        try {
            Todo existingTodo = todoService.getTodoById(id, tenantId);
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), existingTodo.getSection())
                    || !projectAccessService.canAccessProject(tenantId, authentication.getName(), request.getSection())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Todo or project not found", null, java.time.Instant.now().toString()));
            }
            if (!java.util.Objects.equals(existingTodo.getStatus(), request.getStatus())
                    && !workspaceRoleService.canChangeStatus(actor, request.getStatus())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, "You do not have permission to change this ticket's status", null, java.time.Instant.now().toString()));
            }
            Todo updatedTodo = todoService.updateTodo(id, request, tenantId, authentication.getName());
            logger.info("Todo updated successfully with ID: {} for tenant: {}", updatedTodo.getId(), tenantId);
            return ResponseEntity.ok(ApiResponse.success(updatedTodo, "Todo updated successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid todo update request: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error updating todo: {} for tenant: {}", id, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error updating todo: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<Todo>> updateTodoStatus(
            @PathVariable String id,
            @Valid @RequestBody StatusUpdateRequest request,
            Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        UserAccount actor = authService.findByUsernameOrEmailAndTenantId(authentication.getName(), tenantId);
        if (!workspaceRoleService.canChangeStatus(actor, request.status())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to change this ticket's status", null, java.time.Instant.now().toString()));
        }
        try {
            Todo existingTodo = todoService.getTodoById(id, tenantId);
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), existingTodo.getSection())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Todo not found for tenant", null, java.time.Instant.now().toString()));
            }
            Todo updatedTodo = todoService.updateTodoStatus(id, request.status(), tenantId, authentication.getName());
            return ResponseEntity.ok(ApiResponse.success(updatedTodo, "Ticket status updated successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error updating status for todo: {} in tenant: {}", id, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error updating ticket status", null, java.time.Instant.now().toString()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Object>> deleteTodo(@PathVariable String id, Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.DELETE_TICKET)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to delete tickets", null, java.time.Instant.now().toString()));
        }
        logger.info("Deleting todo with ID: {} for tenant: {}", id, tenantId);
        try {
            Todo existingTodo = todoService.getTodoById(id, tenantId);
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), existingTodo.getSection())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Todo not found for tenant", null, java.time.Instant.now().toString()));
            }
            todoService.deleteTodo(id, tenantId, authentication.getName());
            logger.info("Todo deleted successfully with ID: {} for tenant: {}", id, tenantId);
            return ResponseEntity.ok(ApiResponse.success(null, "Todo deleted successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Todo not found for deletion: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error deleting todo: {} for tenant: {}", id, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error deleting todo: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    // ========== SECTION CRUD Endpoints ==========

    @GetMapping("/sections")
    public ResponseEntity<ApiResponse<List<SectionResponse>>> getSections(Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        logger.info("Retrieving sections for tenant: {}", tenantId);
        try {
            List<String> sections =
                    projectAccessService.listAccessibleProjectNames(tenantId, authentication.getName());
            List<SectionResponse> responses = sectionMapper.toResponseList(sections);
            logger.debug("Retrieved {} sections for tenant: {}", responses.size(), tenantId);
            return ResponseEntity.ok(ApiResponse.success(responses, "Sections retrieved successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("No sections found: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error retrieving sections for tenant: {}", tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving sections: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/sections")
    public ResponseEntity<ApiResponse<SectionResponse>> createSection(@Valid @RequestBody SectionRequest request, Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.ADD_SECTION)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to add projects", null, java.time.Instant.now().toString()));
        }
        logger.info("Creating new section for tenant: {} - Name: {}", tenantId, request.getName());
        try {
            String sectionName = todoService.createSection(request.getName(), tenantId, authentication.getName());
            projectAccessService.grantProjectAccess(tenantId, authentication.getName(), sectionName);
            SectionResponse response = sectionMapper.toResponse(sectionName);
            logger.info("Section created successfully: {} for tenant: {}", sectionName, tenantId);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(response, "Section created successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid section request: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error creating section for tenant: {}", tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error creating section: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PutMapping("/sections/{oldName}")
    public ResponseEntity<ApiResponse<SectionResponse>> updateSection(
            @PathVariable String oldName,
            @Valid @RequestBody SectionRequest request,
            Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.ADD_SECTION)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to manage projects", null, java.time.Instant.now().toString()));
        }
        logger.info("Updating section for tenant: {} - Old name: {}, New name: {}", tenantId, oldName, request.getName());
        try {
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), oldName)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Project not found", null, java.time.Instant.now().toString()));
            }
            String updatedName = todoService.updateSection(oldName, request.getName(), tenantId, authentication.getName());
            projectAccessService.renameProjectAssignments(tenantId, oldName, updatedName);
            SectionResponse response = sectionMapper.toResponse(updatedName);
            logger.info("Section updated successfully: {} -> {} for tenant: {}", oldName, updatedName, tenantId);
            return ResponseEntity.ok(ApiResponse.success(response, "Section updated successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid section update request: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error updating section: {} for tenant: {}", oldName, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error updating section: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @DeleteMapping("/sections/{name}")
    public ResponseEntity<ApiResponse<Object>> deleteSection(@PathVariable String name, Authentication authentication) {
        String tenantId = tenantIdFrom(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.DELETE_PROJECT)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(403, "You do not have permission to delete projects", null, java.time.Instant.now().toString()));
        }
        logger.info("Deleting section for tenant: {} - Name: {}", tenantId, name);
        try {
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), name)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Project not found", null, java.time.Instant.now().toString()));
            }
            todoService.deleteSection(name, tenantId, authentication.getName());
            projectAccessService.removeProjectAssignments(tenantId, name);
            logger.info("Section deleted successfully: {} for tenant: {}", name, tenantId);
            return ResponseEntity.ok(ApiResponse.success(null, "Section deleted successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Section not found for deletion: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(404, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error deleting section: {} for tenant: {}", name, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error deleting section: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @GetMapping("/section/{section}")
    public ResponseEntity<ApiResponse<?>> getBySection(@PathVariable String section,
        Authentication authentication,
        @PageableDefault(page = 0, size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam(defaultValue = "false") boolean array) {
        String tenantId = tenantIdFrom(authentication);
        logger.info("Retrieving todos by section: {} for tenant: {} - Page: {}, Size: {}", section, tenantId, pageable.getPageNumber(), pageable.getPageSize());
        try {
            if (!projectAccessService.canAccessProject(tenantId, authentication.getName(), section)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Project not found", null, java.time.Instant.now().toString()));
            }
            var todoPage = todoService.getTodosBySection(tenantId, section, pageable);
            logger.debug("Retrieved {} todos in section: {} for tenant: {}", todoPage.getTotalElements(), section, tenantId);
            if (array) {
                return ResponseEntity.ok(ApiResponse.success(todoPage.getContent(), "Todos by section retrieved successfully"));
            }
            var response = new PageResponse<>(todoPage.getContent(), todoPage.getNumber(), todoPage.getSize(), todoPage.getTotalElements(), todoPage.getTotalPages(), todoPage.isLast());
            return ResponseEntity.ok(ApiResponse.success(response, "Todos by section retrieved successfully"));
        } catch (IllegalArgumentException e) {
            logger.warn("Error retrieving todos by section: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, e.getMessage(), null, java.time.Instant.now().toString()));
        } catch (Exception e) {
            logger.error("Error retrieving todos by section: {} for tenant: {}", section, tenantId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Error retrieving todos by section: " + e.getMessage(), null, java.time.Instant.now().toString()));
        }
    }
}
