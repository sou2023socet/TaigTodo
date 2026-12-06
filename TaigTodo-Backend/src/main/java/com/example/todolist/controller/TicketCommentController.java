package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.CommentRequest;
import com.example.todolist.model.Permission;
import com.example.todolist.model.TicketComment;
import com.example.todolist.security.UserPrincipal;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.ProjectAccessService;
import com.example.todolist.service.TodoService;
import com.example.todolist.repository.TicketCommentRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/todo/{ticketId}/comments")
public class TicketCommentController {
    private final TicketCommentRepository commentRepository;
    private final TodoService todoService;
    private final AuthService authService;
    private final ProjectAccessService projectAccessService;

    public TicketCommentController(
            TicketCommentRepository commentRepository,
            TodoService todoService,
            AuthService authService,
            ProjectAccessService projectAccessService) {
        this.commentRepository = commentRepository;
        this.todoService = todoService;
        this.authService = authService;
        this.projectAccessService = projectAccessService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TicketComment>>> getComments(@PathVariable String ticketId, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!canAccessTicket(ticketId, tenantId, authentication.getName())) {
            return notFound();
        }
        return ResponseEntity.ok(ApiResponse.success(
                commentRepository.findByTenantIdAndTicketIdOrderByCreatedAtAsc(tenantId, ticketId),
                "Comments retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TicketComment>> addComment(
            @PathVariable String ticketId,
            @Valid @RequestBody CommentRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.EDIT_TICKET)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(
                    403, "You do not have permission to comment on tickets", null, Instant.now().toString()));
        }
        if (!canAccessTicket(ticketId, tenantId, authentication.getName())) {
            return notFound();
        }
        TicketComment comment = new TicketComment();
        comment.setTenantId(tenantId);
        comment.setTicketId(ticketId);
        comment.setAuthorUsername(authentication.getName());
        comment.setBody(request.getBody().trim());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                commentRepository.save(comment), "Comment added successfully"));
    }

    private String tenantId(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal userPrincipal) return userPrincipal.getTenantId();
        return authService.findByUsername(authentication.getName()).getTenantId();
    }

    private boolean canAccessTicket(String ticketId, String tenantId, String username) {
        try {
            return projectAccessService.canAccessProject(
                    tenantId, username, todoService.getTodoById(ticketId, tenantId).getSection());
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private <T> ResponseEntity<ApiResponse<T>> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(404, "Ticket not found", null, Instant.now().toString()));
    }
}
