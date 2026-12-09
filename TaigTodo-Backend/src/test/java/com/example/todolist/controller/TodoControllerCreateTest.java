package com.example.todolist.controller;

import com.example.todolist.dto.TodoRequest;
import com.example.todolist.mapper.SectionMapper;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.Permission;
import com.example.todolist.model.Priority;
import com.example.todolist.model.Todo;
import com.example.todolist.model.TicketType;
import com.example.todolist.model.UserAccount;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.ProjectAccessService;
import com.example.todolist.service.TodoService;
import com.example.todolist.service.WorkspaceRoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TodoControllerCreateTest {
    @Mock private TodoService todoService;
    @Mock private AuthService authService;
    @Mock private SectionMapper sectionMapper;
    @Mock private WorkspaceRoleService workspaceRoleService;
    @Mock private ProjectAccessService projectAccessService;

    private TodoController controller;
    private UserAccount actor;

    @BeforeEach
    void setUp() {
        controller = new TodoController(todoService, authService, sectionMapper, workspaceRoleService, projectAccessService);
        actor = new UserAccount();
        actor.setUsername("member");
        actor.setTenantId("tenant-a");
        actor.setAccountStatus(AccountStatus.ACTIVE);
        when(authService.findByUsernameOrEmailAndTenantId("member", "tenant-a")).thenReturn(actor);
    }

    @Test
    void deniesCreationWithoutCreatePermission() {
        when(authService.hasPermission(actor, Permission.CREATE_TICKET)).thenReturn(false);

        assertThat(controller.createTodo(request(), authentication()).getStatusCode().value()).isEqualTo(403);
        verifyNoInteractions(todoService, projectAccessService, workspaceRoleService);
    }

    @Test
    void hidesProjectsTheRequesterCannotAccess() {
        when(authService.hasPermission(actor, Permission.CREATE_TICKET)).thenReturn(true);
        when(projectAccessService.canAccessProject("tenant-a", "member", "Atlas")).thenReturn(false);

        assertThat(controller.createTodo(request(), authentication()).getStatusCode().value()).isEqualTo(404);
        verifyNoInteractions(todoService, workspaceRoleService);
    }

    @Test
    void deniesCreationAtAStatusTheRequesterCannotSet() {
        when(authService.hasPermission(actor, Permission.CREATE_TICKET)).thenReturn(true);
        when(projectAccessService.canAccessProject("tenant-a", "member", "Atlas")).thenReturn(true);
        when(workspaceRoleService.canCreateAtStatus(actor, "OPEN")).thenReturn(false);

        assertThat(controller.createTodo(request(), authentication()).getStatusCode().value()).isEqualTo(403);
        verifyNoInteractions(todoService);
    }

    @Test
    void createsTicketWhenPermissionProjectAndInitialStatusAreAllowed() {
        TodoRequest request = request();
        Todo created = new Todo();
        created.setId("ticket-1");
        when(authService.hasPermission(actor, Permission.CREATE_TICKET)).thenReturn(true);
        when(projectAccessService.canAccessProject("tenant-a", "member", "Atlas")).thenReturn(true);
        when(workspaceRoleService.canCreateAtStatus(actor, "OPEN")).thenReturn(true);
        when(todoService.createTodo(request, "tenant-a", "member")).thenReturn(created);

        ResponseEntity<?> response = controller.createTodo(request, authentication());

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        verify(todoService).createTodo(request, "tenant-a", "member");
    }

    @Test
    void rejectsAssigneesWithoutAccessToTheProject() {
        TodoRequest request = request();
        request.setAssigneeUsername("other-member");
        UserAccount assignee = new UserAccount();
        assignee.setUsername("other-member");
        assignee.setAccountStatus(AccountStatus.ACTIVE);
        when(authService.hasPermission(actor, Permission.CREATE_TICKET)).thenReturn(true);
        when(projectAccessService.canAccessProject("tenant-a", "member", "Atlas")).thenReturn(true);
        when(workspaceRoleService.canCreateAtStatus(actor, "OPEN")).thenReturn(true);
        when(authService.findByUsernameOrEmailAndTenantId("other-member", "tenant-a")).thenReturn(assignee);
        when(projectAccessService.canAccessProject("tenant-a", "other-member", "Atlas")).thenReturn(false);

        assertThat(controller.createTodo(request, authentication()).getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(todoService);
    }

    private TodoRequest request() {
        TodoRequest request = new TodoRequest();
        request.setTopic("Test ticket");
        request.setSummaryPoints("Ticket details");
        request.setStatus("OPEN");
        request.setPriority(Priority.MEDIUM);
        request.setSection("Atlas");
        request.setTicketType(TicketType.TASK);
        return request;
    }

    private Authentication authentication() {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken("member", null, List.of());
        authentication.setDetails("tenant-a");
        return authentication;
    }
}
