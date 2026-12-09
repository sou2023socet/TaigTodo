package com.example.todolist.service;

import com.example.todolist.dto.WorkspaceRoleRequest;
import com.example.todolist.model.Permission;
import com.example.todolist.model.TeamRole;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.WorkspaceRole;
import com.example.todolist.model.WorkflowStatus;
import com.example.todolist.repository.UserRepository;
import com.example.todolist.repository.WorkspaceRoleRepository;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class WorkspaceRoleService {
    private final WorkspaceRoleRepository roleRepository;
    private final UserRepository userRepository;
    private final WorkflowStatusService workflowStatusService;

    public WorkspaceRoleService(WorkspaceRoleRepository roleRepository, UserRepository userRepository,
                                WorkflowStatusService workflowStatusService) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.workflowStatusService = workflowStatusService;
    }

    public List<WorkspaceRole> list(String tenantId) {
        ensureDefaults(tenantId);
        return roleRepository.findByTenantIdOrderByNameAsc(tenantId);
    }

    public WorkspaceRole requireRole(String tenantId, String name) {
        ensureDefaults(tenantId);
        return roleRepository.findByTenantIdAndName(tenantId, name)
                .orElseThrow(() -> new IllegalArgumentException("Role not found"));
    }

    public WorkspaceRole save(String tenantId, WorkspaceRoleRequest request, String previousName) {
        String name = request.name().trim().toUpperCase();
        if (!name.matches("[A-Z][A-Z0-9 _-]{1,39}")) {
            throw new IllegalArgumentException("Role name may contain letters, numbers, spaces, hyphens, and underscores");
        }
        Set<String> validStatuses = workflowStatusService.list(tenantId).stream()
                .map(WorkflowStatus::getKey).collect(java.util.stream.Collectors.toSet());
        if (request.statusPermissions() != null && !validStatuses.containsAll(request.statusPermissions())) {
            throw new IllegalArgumentException("Role contains an unknown ticket status");
        }
        WorkspaceRole role;
        if (previousName == null) {
            if (roleRepository.findByTenantIdAndName(tenantId, name).isPresent()) {
                throw new IllegalArgumentException("A role with this name already exists");
            }
            role = new WorkspaceRole();
            role.setTenantId(tenantId);
            role.setSystem(false);
        } else {
            role = requireRole(tenantId, previousName);
            if ("OWNER".equals(previousName)) {
                throw new IllegalArgumentException("The OWNER role is protected");
            }
            if (!previousName.equals(name)
                    && roleRepository.findByTenantIdAndName(tenantId, name).isPresent()) {
                throw new IllegalArgumentException("A role with this name already exists");
            }
            if (!previousName.equals(name)) {
                List<UserAccount> members = userRepository.findByTenantIdOrderByNameAsc(tenantId);
                members.stream().filter(user -> previousName.equals(user.getRole()))
                        .forEach(user -> user.setRole(name));
                userRepository.saveAll(members);
            }
        }
        role.setName(name);
        role.setPermissions(request.permissions() == null ? Set.of() : Set.copyOf(request.permissions()));
        role.setStatusPermissions(request.statusPermissions() == null
                ? Set.of() : Set.copyOf(request.statusPermissions()));
        return roleRepository.save(role);
    }

    public void delete(String tenantId, String name) {
        WorkspaceRole role = requireRole(tenantId, name);
        if (role.isSystem()) throw new IllegalArgumentException("Built-in roles cannot be deleted");
        if (userRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .anyMatch(user -> name.equals(user.getRole()))) {
            throw new IllegalArgumentException("Reassign members before deleting this role");
        }
        roleRepository.delete(role);
    }

    public Set<Permission> effectivePermissions(UserAccount user) {
        String roleName = roleName(user.getRole());
        if ("OWNER".equals(roleName)) return Set.of(Permission.values());
        WorkspaceRole role = requireRole(user.getTenantId(), roleName);
        Set<Permission> effective = new HashSet<>(role.getPermissions());
        if (user.getPermissions() != null) effective.addAll(user.getPermissions());
        if (user.getDeniedPermissions() != null) effective.removeAll(user.getDeniedPermissions());
        return Set.copyOf(effective);
    }

    public boolean canChangeStatus(UserAccount user, String status) {
        return canChangeStatus(user, workflowStatusService.requireStatus(user.getTenantId(), status));
    }

    public boolean canCreateAtStatus(UserAccount user, String status) {
        List<WorkflowStatus> statuses = workflowStatusService.list(user.getTenantId());
        WorkflowStatus targetStatus = statuses.stream()
                .filter(candidate -> candidate.getKey().equals(status))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown ticket status"));
        if (!targetStatus.isCompleted() && !statuses.isEmpty() && statuses.get(0).getKey().equals(status)) {
            return true;
        }
        return canChangeStatus(user, targetStatus);
    }

    private boolean canChangeStatus(UserAccount user, WorkflowStatus targetStatus) {
        Set<Permission> permissions = effectivePermissions(user);
        Permission required = targetStatus.isCompleted() ? Permission.CLOSE_TICKET : Permission.EDIT_TICKET;
        if (!permissions.contains(required)) return false;
        if ("OWNER".equals(roleName(user.getRole()))) return true;
        WorkspaceRole role = requireRole(user.getTenantId(), roleName(user.getRole()));
        Set<String> allowedStatuses = role.getStatusPermissions();
        return allowedStatuses == null || allowedStatuses.isEmpty() || allowedStatuses.contains(targetStatus.getKey());
    }

    public static String roleName(String role) {
        return role == null || role.isBlank() ? TeamRole.DEVELOPER.name() : role;
    }

    private void ensureDefaults(String tenantId) {
        if (!roleRepository.findByTenantIdOrderByNameAsc(tenantId).isEmpty()) return;
        for (TeamRole defaultRole : TeamRole.values()) {
            WorkspaceRole role = new WorkspaceRole();
            role.setTenantId(tenantId);
            role.setName(defaultRole.name());
            role.setSystem(true);
            role.setPermissions(defaultPermissions(defaultRole));
            role.setStatusPermissions(Set.of());
            roleRepository.save(role);
        }
    }

    private Set<Permission> defaultPermissions(TeamRole role) {
        if (role == TeamRole.OWNER) return Set.of(Permission.values());
        if (role == TeamRole.ADMIN) {
            Set<Permission> permissions = new HashSet<>(Arrays.asList(Permission.values()));
            permissions.remove(Permission.MANAGE_ROLES);
            permissions.remove(Permission.MANAGE_STATUSES);
            return Set.copyOf(permissions);
        }
        if (role == TeamRole.TESTER) {
            return Set.of(Permission.CLOSE_TICKET, Permission.EDIT_TICKET);
        }
        return Set.of(Permission.CREATE_TICKET, Permission.EDIT_TICKET);
    }
}
