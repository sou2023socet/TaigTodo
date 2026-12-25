package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.AccountStatusRequest;
import com.example.todolist.dto.CreateMemberRequest;
import com.example.todolist.dto.MemberResponse;
import com.example.todolist.dto.MemberProfileRequest;
import com.example.todolist.dto.ProjectMembershipRequest;
import com.example.todolist.dto.ProjectMembershipResponse;
import com.example.todolist.dto.RoleRequest;
import com.example.todolist.dto.TeamSettingsResponse;
import com.example.todolist.dto.WorkspaceRoleRequest;
import com.example.todolist.dto.WorkspaceRoleResponse;
import com.example.todolist.config.FrontendOriginResolver;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.Permission;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.WorkspaceRole;
import com.example.todolist.security.UserPrincipal;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.AvatarStorageService;
import com.example.todolist.service.AuthEmailWorkflowService;
import com.example.todolist.service.ProjectAccessService;
import com.example.todolist.service.TodoService;
import com.example.todolist.service.WorkspaceRoleService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/team")
public class TeamController {
    private static final Logger logger = LoggerFactory.getLogger(TeamController.class);
    private final AuthService authService;
    private final WorkspaceRoleService roleService;
    private final AvatarStorageService avatarStorage;
    private final AuthEmailWorkflowService emailWorkflow;
    private final FrontendOriginResolver frontendOriginResolver;
    private final ProjectAccessService projectAccessService;
    private final TodoService todoService;

    public TeamController(
            AuthService authService, WorkspaceRoleService roleService,
            AvatarStorageService avatarStorage, AuthEmailWorkflowService emailWorkflow,
            FrontendOriginResolver frontendOriginResolver,
            ProjectAccessService projectAccessService, TodoService todoService) {
        this.authService = authService;
        this.roleService = roleService;
        this.avatarStorage = avatarStorage;
        this.emailWorkflow = emailWorkflow;
        this.frontendOriginResolver = frontendOriginResolver;
        this.projectAccessService = projectAccessService;
        this.todoService = todoService;
    }

    @GetMapping("/projects")
    public ResponseEntity<ApiResponse<List<String>>> getProjectOptions(Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.ADD_MEMBER)) {
            return forbidden("You do not have permission to assign projects to team members");
        }
        return ResponseEntity.ok(ApiResponse.success(
                projectAccessService.listTenantProjectNames(tenantId), "Project options retrieved"));
    }

    @GetMapping("/members/{username}/projects")
    public ResponseEntity<ApiResponse<ProjectMembershipResponse>> getMemberProjects(
            @PathVariable String username, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.ADD_MEMBER)) {
            return forbidden("You do not have permission to view project assignments");
        }
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        ProjectMembershipResponse response = new ProjectMembershipResponse(
                member.getUsername(), projectAccessService.getAssignedProjectNames(tenantId, member.getUsername()));
        return ResponseEntity.ok(ApiResponse.success(response, "Project assignments retrieved"));
    }

    @PutMapping("/members/{username}/projects")
    public ResponseEntity<ApiResponse<ProjectMembershipResponse>> setMemberProjects(
            @PathVariable String username,
            @Valid @RequestBody ProjectMembershipRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!authService.hasPermission(authentication.getName(), tenantId, Permission.ADD_MEMBER)) {
            return forbidden("You do not have permission to assign projects to team members");
        }
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        try {
            Set<String> assigned = projectAccessService.replaceAssignedProjects(
                    tenantId, member.getUsername(), request.projectNames());
            return ResponseEntity.ok(ApiResponse.success(
                    new ProjectMembershipResponse(member.getUsername(), assigned), "Project assignments updated"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @GetMapping("/members")
    public ResponseEntity<ApiResponse<List<MemberResponse>>> getMembers(Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        boolean canViewPrivateDetails = canManageTeam(actor);
        List<MemberResponse> members = authService.findMembers(tenantId).stream()
                .map(member -> toResponse(member, canViewPrivateDetails || member.getUsername().equals(actor.getUsername())))
                .toList();
        return ResponseEntity.ok(ApiResponse.success(members, "Team members retrieved successfully"));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<TeamSettingsResponse>> getSettings(Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        String role = roleOf(actor);
        boolean canViewPrivateDetails = canManageTeam(actor);
        List<MemberResponse> members = authService.findMembers(tenantId).stream()
                .map(member -> toResponse(member, canViewPrivateDetails || member.getUsername().equals(actor.getUsername())))
                .toList();
        Set<Permission> effectivePermissions = roleService.effectivePermissions(actor);
        Set<Permission> basePermissions = roleService.requireRole(tenantId, role).getPermissions();
        TeamSettingsResponse settings = new TeamSettingsResponse(
                actor.getUsername(),
                role,
                effectivePermissions,
                basePermissions,
                authService.hasPermission(actor.getUsername(), tenantId, Permission.ADD_MEMBER),
                canManageTeam(actor),
                authService.hasPermission(actor.getUsername(), tenantId, Permission.MANAGE_ROLES),
                authService.hasPermission(actor.getUsername(), tenantId, Permission.MANAGE_STATUSES),
                members);
        return ResponseEntity.ok(ApiResponse.success(settings, "Team settings retrieved successfully"));
    }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<WorkspaceRoleResponse>>> getRoles(Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        if (!canManageTeam(actor) && !canManageRoles(actor)) {
            return forbidden("You do not have permission to view workspace roles");
        }
        List<WorkspaceRoleResponse> roles = roleService.list(tenantId).stream().map(this::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(roles, "Workspace roles retrieved successfully"));
    }

    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<WorkspaceRoleResponse>> createRole(
            @Valid @RequestBody WorkspaceRoleRequest request, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!canManageRoles(currentUser(authentication, tenantId))) {
            return forbidden("You do not have permission to manage workspace roles");
        }
        try {
            WorkspaceRole role = roleService.save(tenantId, request, null);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(toResponse(role), "Workspace role created"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @PutMapping("/roles/{name}")
    public ResponseEntity<ApiResponse<WorkspaceRoleResponse>> updateRoleDefinition(
            @PathVariable String name,
            @Valid @RequestBody WorkspaceRoleRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!canManageRoles(currentUser(authentication, tenantId))) {
            return forbidden("You do not have permission to manage workspace roles");
        }
        try {
            WorkspaceRole role = roleService.save(tenantId, request, name);
            return ResponseEntity.ok(ApiResponse.success(toResponse(role), "Workspace role updated"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @DeleteMapping("/roles/{name}")
    public ResponseEntity<ApiResponse<Object>> deleteRole(@PathVariable String name, Authentication authentication) {
        String tenantId = tenantId(authentication);
        if (!canManageRoles(currentUser(authentication, tenantId))) {
            return forbidden("You do not have permission to manage workspace roles");
        }
        try {
            roleService.delete(tenantId, name);
            return ResponseEntity.ok(ApiResponse.success(null, "Workspace role deleted"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @PutMapping("/members/{username}/role")
    public ResponseEntity<ApiResponse<MemberResponse>> updateMemberRole(
            @PathVariable String username,
            @Valid @RequestBody RoleRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        if (!canManageTeam(actor)) return forbidden("You do not have permission to manage team roles");
        UserAccount existing = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        if ("OWNER".equals(roleOf(existing)) && !"OWNER".equals(roleOf(actor))) {
            return forbidden("Only the owner can change the owner role");
        }
        if ("OWNER".equals(roleOf(actor)) && actor.getUsername().equals(existing.getUsername())
                && !"OWNER".equals(request.getRole())) {
            return badRequest("The owner cannot remove their own owner role");
        }
        if ("ADMIN".equals(request.getRole()) && !isManager(roleOf(actor))) return forbidden("Only managers can assign admin roles");
        if ("OWNER".equals(request.getRole()) && !"OWNER".equals(roleOf(actor))) return forbidden("Only the owner can assign the owner role");
        try {
            UserAccount updated = authService.updateMemberRole(
                    existing.getUsername(), tenantId, request.getRole(), request.getPermissions(), request.getDeniedPermissions());
            return ResponseEntity.ok(ApiResponse.success(toResponse(updated, true), "Team role updated"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @PutMapping("/members/{username}")
    public ResponseEntity<ApiResponse<MemberResponse>> updateMemberProfile(
            @PathVariable String username,
            @Valid @RequestBody MemberProfileRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        if (!canManageTeam(actor)) return forbidden("You do not have permission to edit team profiles");
        UserAccount existing = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        if ("OWNER".equals(roleOf(existing)) && !isManager(roleOf(actor))) return forbidden("Only workspace managers can edit the owner profile");
        if ("OWNER".equals(roleOf(existing)) && !"OWNER".equals(roleOf(actor))
                && (!request.name().equals(existing.getName())
                || !request.emailAddress().equalsIgnoreCase(existing.getEmailAddress()))) {
            return forbidden("Only the owner can edit the owner profile details");
        }
        try {
            String previousUsername = existing.getUsername();
            String previousEmailAddress = existing.getEmailAddress();
            String frontendOrigin = previousEmailAddress.equalsIgnoreCase(request.emailAddress())
                    ? null : frontendOriginResolver.resolve(servletRequest);
            String newUsername = request.username().trim();
            Set<String> assignedProjects = previousUsername.equals(newUsername)
                    ? null : projectAccessService.getAssignedProjectNames(tenantId, previousUsername);
            UserAccount updated = authService.updateMemberProfile(
                    previousUsername, tenantId, request.name(), request.emailAddress(),
                    newUsername, request.temporaryPassword());
            if (assignedProjects != null) {
                projectAccessService.replaceAssignedProjects(tenantId, newUsername, assignedProjects);
                todoService.renameAssignee(tenantId, previousUsername, newUsername);
            }
            if (!previousEmailAddress.equalsIgnoreCase(updated.getEmailAddress())) {
                try {
                    emailWorkflow.sendVerification(updated, frontendOrigin);
                } catch (MailException ex) {
                    logger.error("Unable to send email verification after team member email change", ex);
                    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(
                            503, "Profile updated, but email confirmation could not be sent. Please retry later.",
                            null, Instant.now().toString()));
                }
            }
            return ResponseEntity.ok(ApiResponse.success(toResponse(updated, true), "Team member profile updated"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @PostMapping("/members")
    public ResponseEntity<ApiResponse<MemberResponse>> addMember(
            @Valid @RequestBody CreateMemberRequest request, Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        if (!authService.hasPermission(actor.getUsername(), tenantId, Permission.ADD_MEMBER)) return forbidden("You do not have permission to add team members");
        if (!canManageTeam(actor) && request.getPermissions() != null && !request.getPermissions().isEmpty()) {
            return forbidden("You do not have permission to assign permission overrides");
        }
        if ("OWNER".equals(request.getRole()) && !"OWNER".equals(roleOf(actor))) return forbidden("Only the owner can assign the owner role");
        if ("ADMIN".equals(request.getRole()) && !isManager(roleOf(actor))) return forbidden("Only managers can assign admin roles");
        try {
            if (request.getProjectNames() != null) {
                projectAccessService.validateProjectNames(tenantId, request.getProjectNames());
            }
            UserAccount member = authService.createMember(request, tenantId);
            if (request.getProjectNames() != null) {
                projectAccessService.replaceAssignedProjects(
                        tenantId, member.getUsername(), request.getProjectNames());
            }
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(toResponse(member, true), "Team member added"));
        } catch (IllegalArgumentException ex) {
            return badRequest(ex.getMessage());
        }
    }

    @PatchMapping("/members/{username}/status")
    public ResponseEntity<ApiResponse<MemberResponse>> updateMemberStatus(
            @PathVariable String username,
            @Valid @RequestBody AccountStatusRequest request,
            Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        if (!canManageTeam(actor)) return forbidden("You do not have permission to update member status");
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        if ("OWNER".equals(roleOf(member))) return forbidden("The owner account cannot be disabled");
        member.setAccountStatus(request.status());
        UserAccount updated = authService.saveMember(member);
        return ResponseEntity.ok(ApiResponse.success(toResponse(updated, true), "Member status updated"));
    }

    @DeleteMapping("/members/{username}")
    public ResponseEntity<ApiResponse<Object>> deleteMember(@PathVariable String username, Authentication authentication) {
        String tenantId = tenantId(authentication);
        UserAccount actor = currentUser(authentication, tenantId);
        if (!authService.hasPermission(actor.getUsername(), tenantId, Permission.DELETE_MEMBER)) return forbidden("You do not have permission to delete team members");
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        if (actor.getUsername().equals(member.getUsername())) return badRequest("You cannot delete your own account");
        if ("OWNER".equals(roleOf(member))) return forbidden("The owner account cannot be deleted");
        authService.deleteMember(member.getUsername(), tenantId);
        return ResponseEntity.ok(ApiResponse.success(null, "Team member deleted"));
    }

    private MemberResponse toResponse(UserAccount member, boolean showPrivate) {
        String role = roleOf(member);
        Set<Permission> base = roleService.requireRole(member.getTenantId(), role).getPermissions();
        return new MemberResponse(
                member.getUsername(),
                member.getName(),
                showPrivate ? member.getEmailAddress() : null,
                role,
                base,
                showPrivate ? member.getPermissions() : null,
                showPrivate ? member.getDeniedPermissions() : null,
                showPrivate ? roleService.effectivePermissions(member) : null,
                member.getAccountStatus(),
                avatarStorage.dataUrl(member.getAvatarFileName()));
    }

    private WorkspaceRoleResponse toResponse(WorkspaceRole role) {
        return new WorkspaceRoleResponse(role.getName(), role.getPermissions(), role.getStatusPermissions(), role.isSystem());
    }

    private UserAccount currentUser(Authentication authentication, String tenantId) {
        return authService.findByUsernameOrEmailAndTenantId(authentication.getName(), tenantId);
    }

    private String tenantId(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal userPrincipal) return userPrincipal.getTenantId();
        return authService.findByUsername(authentication.getName()).getTenantId();
    }

    private String roleOf(UserAccount user) {
        return WorkspaceRoleService.roleName(user.getRole());
    }

    private boolean isManager(String role) {
        return "OWNER".equals(role) || "ADMIN".equals(role);
    }

    private boolean canManageTeam(UserAccount user) {
        return authService.hasPermission(user.getUsername(), user.getTenantId(), Permission.MANAGE_TEAM);
    }

    private boolean canManageRoles(UserAccount user) {
        return authService.hasPermission(user.getUsername(), user.getTenantId(), Permission.MANAGE_ROLES);
    }

    private <T> ResponseEntity<ApiResponse<T>> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(403, message, null, Instant.now().toString()));
    }

    private <T> ResponseEntity<ApiResponse<T>> badRequest(String message) {
        return ResponseEntity.badRequest().body(ApiResponse.error(400, message, null, Instant.now().toString()));
    }
}
