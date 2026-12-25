package com.example.todolist.controller;

import com.example.todolist.dto.TeamSettingsResponse;
import com.example.todolist.dto.MemberProfileRequest;
import com.example.todolist.dto.WorkflowStatusRequest;
import com.example.todolist.dto.WorkspaceRoleRequest;
import com.example.todolist.config.FrontendOriginResolver;
import com.example.todolist.model.Permission;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.WorkflowStatus;
import com.example.todolist.model.WorkspaceRole;
import com.example.todolist.service.AuthEmailWorkflowService;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.AvatarStorageService;
import com.example.todolist.service.ProjectAccessService;
import com.example.todolist.service.TodoService;
import com.example.todolist.service.WorkflowStatusService;
import com.example.todolist.service.WorkspaceRoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionManagementControllerTest {
    @Mock private AuthService authService;
    @Mock private WorkspaceRoleService roleService;
    @Mock private AvatarStorageService avatarStorage;
    @Mock private AuthEmailWorkflowService emailWorkflow;
    @Mock private FrontendOriginResolver frontendOriginResolver;
    @Mock private ProjectAccessService projectAccessService;
    @Mock private TodoService todoService;
    @Mock private WorkflowStatusService statusService;
    @Mock private Authentication authentication;

    private UserAccount actor;

    @BeforeEach
    void setUp() {
        actor = new UserAccount();
        actor.setUsername("manager");
        actor.setTenantId("tenant-a");
        actor.setRole("CUSTOM_MANAGER");
        when(authentication.getName()).thenReturn(actor.getUsername());
        when(authService.findByUsername(actor.getUsername())).thenReturn(actor);
    }

    @Test
    void teamSettingsReportsRoleAndStatusManagementFromEffectivePermissions() {
        TeamController controller = new TeamController(
                authService, roleService, avatarStorage, emailWorkflow, frontendOriginResolver,
                projectAccessService, todoService);
        when(authService.findByUsernameOrEmailAndTenantId(actor.getUsername(), "tenant-a")).thenReturn(actor);
        WorkspaceRole role = new WorkspaceRole();
        role.setTenantId("tenant-a");
        role.setName("CUSTOM_MANAGER");
        role.setPermissions(Set.of(Permission.MANAGE_ROLES, Permission.MANAGE_STATUSES));
        when(authService.findMembers("tenant-a")).thenReturn(List.of());
        when(roleService.effectivePermissions(actor))
                .thenReturn(Set.of(Permission.MANAGE_ROLES, Permission.MANAGE_STATUSES));
        when(roleService.requireRole("tenant-a", "CUSTOM_MANAGER")).thenReturn(role);
        when(authService.hasPermission(actor.getUsername(), "tenant-a", Permission.ADD_MEMBER)).thenReturn(false);
        when(authService.hasPermission(actor.getUsername(), "tenant-a", Permission.MANAGE_TEAM)).thenReturn(false);
        when(authService.hasPermission(actor.getUsername(), "tenant-a", Permission.MANAGE_ROLES)).thenReturn(true);
        when(authService.hasPermission(actor.getUsername(), "tenant-a", Permission.MANAGE_STATUSES)).thenReturn(true);

        TeamSettingsResponse settings = controller.getSettings(authentication).getBody().getData();

        assertThat(settings.canManageRoles()).isTrue();
        assertThat(settings.canManageStatuses()).isTrue();
        assertThat(settings.canAssignRoles()).isFalse();
    }

    @Test
    void roleDefinitionsCanBeManagedByTheManageRolesPermissionWithoutManageTeam() {
        TeamController controller = new TeamController(
                authService, roleService, avatarStorage, emailWorkflow, frontendOriginResolver,
                projectAccessService, todoService);
        when(authService.findByUsernameOrEmailAndTenantId(actor.getUsername(), "tenant-a")).thenReturn(actor);
        when(authService.hasPermission(actor.getUsername(), "tenant-a", Permission.MANAGE_ROLES)).thenReturn(true);
        WorkspaceRole created = new WorkspaceRole();
        created.setName("ANALYST");
        created.setPermissions(Set.of(Permission.CREATE_TICKET));
        created.setStatusPermissions(Set.of());
        WorkspaceRoleRequest request = new WorkspaceRoleRequest(
                "ANALYST", Set.of(Permission.CREATE_TICKET), Set.of());
        when(roleService.save("tenant-a", request, null)).thenReturn(created);

        var response = controller.createRole(request, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(roleService).save("tenant-a", request, null);
    }

    @Test
    void ownerCredentialUpdatesPreserveProjectGrantsAndTicketAssignments() {
        UserAccount owner = new UserAccount("owner", "old-hash", "tenant-a", "owner@example.com");
        owner.setName("Owner");
        owner.setRole("OWNER");
        UserAccount updated = new UserAccount("new-owner", "new-hash", "tenant-a", "owner@example.com");
        updated.setRole("OWNER");
        actor.setRole("ADMIN");
        WorkspaceRole ownerRole = new WorkspaceRole();
        ownerRole.setName("OWNER");
        ownerRole.setPermissions(Set.of(Permission.values()));
        TeamController controller = new TeamController(
                authService, roleService, avatarStorage, emailWorkflow, frontendOriginResolver,
                projectAccessService, todoService);
        when(authService.findByUsernameOrEmailAndTenantId("manager", "tenant-a")).thenReturn(actor);
        when(authService.findByUsernameOrEmailAndTenantId("owner", "tenant-a")).thenReturn(owner);
        when(authService.hasPermission("manager", "tenant-a", Permission.MANAGE_TEAM)).thenReturn(true);
        when(projectAccessService.getAssignedProjectNames("tenant-a", "owner")).thenReturn(Set.of("Atlas"));
        when(authService.updateMemberProfile(
                "owner", "tenant-a", "Owner", "owner@example.com", "new-owner", "temporary-password"))
                .thenReturn(updated);
        when(roleService.requireRole("tenant-a", "OWNER")).thenReturn(ownerRole);
        when(roleService.effectivePermissions(updated)).thenReturn(Set.of(Permission.values()));

        var response = controller.updateMemberProfile(
                "owner",
                new MemberProfileRequest("new-owner", "Owner", "owner@example.com", "temporary-password"),
                authentication,
                null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().username()).isEqualTo("new-owner");
        verify(projectAccessService).replaceAssignedProjects("tenant-a", "new-owner", Set.of("Atlas"));
        verify(todoService).renameAssignee("tenant-a", "owner", "new-owner");
    }

    @Test
    void workflowStatusesCanBeManagedByTheManageStatusesPermission() {
        WorkflowStatusController controller = new WorkflowStatusController(statusService, authService);
        when(authService.hasPermission(actor.getUsername(), "tenant-a", Permission.MANAGE_STATUSES)).thenReturn(true);
        WorkflowStatus status = new WorkflowStatus();
        status.setKey("READY");
        status.setLabel("Ready");
        status.setColor("#5263DF");
        WorkflowStatusRequest request = new WorkflowStatusRequest("READY", "Ready", "#5263DF", 0, false);
        when(statusService.create("tenant-a", request)).thenReturn(status);

        var response = controller.create(request, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(statusService).create("tenant-a", request);
    }
}
