package com.example.todolist.service;

import com.example.todolist.model.UserAccount;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Service
public class ProjectAccessService {
    private final AuthService authService;
    private final TodoService todoService;
    private final ProjectAccessEncryptionService encryptionService;

    public ProjectAccessService(
            AuthService authService,
            TodoService todoService,
            ProjectAccessEncryptionService encryptionService) {
        this.authService = authService;
        this.todoService = todoService;
        this.encryptionService = encryptionService;
    }

    public List<String> listAccessibleProjectNames(String tenantId, String username) {
        List<String> activeProjects = todoService.getSections(tenantId);
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        if (isWorkspaceManager(member)) {
            return activeProjects;
        }
        Set<String> assigned = encryptionService.decrypt(
                member.getTenantId(), member.getUsername(), member.getEncryptedProjectNames());
        return activeProjects.stream().filter(assigned::contains).toList();
    }

    public List<String> listTenantProjectNames(String tenantId) {
        return todoService.getSections(tenantId).stream().sorted().toList();
    }

    public Set<String> getAssignedProjectNames(String tenantId, String username) {
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        return encryptionService.decrypt(
                member.getTenantId(), member.getUsername(), member.getEncryptedProjectNames());
    }

    public Set<String> validateProjectNames(String tenantId, Collection<String> projectNames) {
        Set<String> normalized = new TreeSet<>();
        if (projectNames != null) {
            for (String projectName : projectNames) {
                if (projectName == null || projectName.isBlank()) {
                    throw new IllegalArgumentException("Project names must not be blank");
                }
                normalized.add(projectName.trim());
            }
        }
        if (!todoService.getSections(tenantId).containsAll(normalized)) {
            throw new IllegalArgumentException("One or more projects do not exist in this workspace");
        }
        return Set.copyOf(normalized);
    }

    public Set<String> replaceAssignedProjects(String tenantId, String username, Collection<String> projectNames) {
        Set<String> validated = validateProjectNames(tenantId, projectNames);
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        member.setEncryptedProjectNames(encryptionService.encrypt(
                member.getTenantId(), member.getUsername(), validated));
        authService.saveMember(member);
        return validated;
    }

    public void grantProjectAccess(String tenantId, String username, String projectName) {
        Set<String> assigned = new LinkedHashSet<>(getAssignedProjectNames(tenantId, username));
        assigned.add(projectName);
        replaceAssignedProjects(tenantId, username, assigned);
    }

    public boolean canAccessProject(String tenantId, String username, String projectName) {
        if (projectName == null || !todoService.getSections(tenantId).contains(projectName)) {
            return false;
        }
        UserAccount member = authService.findByUsernameOrEmailAndTenantId(username, tenantId);
        if (isWorkspaceManager(member)) {
            return true;
        }
        return encryptionService.decrypt(
                member.getTenantId(), member.getUsername(), member.getEncryptedProjectNames()).contains(projectName);
    }

    public void renameProjectAssignments(String tenantId, String oldName, String newName) {
        for (UserAccount member : authService.findMembers(tenantId)) {
            Set<String> assigned = new LinkedHashSet<>(encryptionService.decrypt(
                    member.getTenantId(), member.getUsername(), member.getEncryptedProjectNames()));
            if (assigned.remove(oldName)) {
                assigned.add(newName);
                member.setEncryptedProjectNames(encryptionService.encrypt(
                        member.getTenantId(), member.getUsername(), assigned));
                authService.saveMember(member);
            }
        }
    }

    public void removeProjectAssignments(String tenantId, String projectName) {
        for (UserAccount member : authService.findMembers(tenantId)) {
            Set<String> assigned = new LinkedHashSet<>(encryptionService.decrypt(
                    member.getTenantId(), member.getUsername(), member.getEncryptedProjectNames()));
            if (assigned.remove(projectName)) {
                member.setEncryptedProjectNames(encryptionService.encrypt(
                        member.getTenantId(), member.getUsername(), assigned));
                authService.saveMember(member);
            }
        }
    }

    private boolean isWorkspaceManager(UserAccount member) {
        String role = WorkspaceRoleService.roleName(member.getRole());
        return "OWNER".equals(role) || "ADMIN".equals(role);
    }
}
