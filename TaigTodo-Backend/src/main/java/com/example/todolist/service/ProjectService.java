package com.example.todolist.service;

import com.example.todolist.dto.ProjectSettingsRequest;
import com.example.todolist.dto.ProjectSettingsResponse;
import com.example.todolist.dto.ProjectSummaryResponse;
import com.example.todolist.model.Permission;
import com.example.todolist.model.Section;
import com.example.todolist.model.Status;
import com.example.todolist.repository.SectionRepository;
import com.example.todolist.repository.TodoRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProjectService {
    private final TodoService todoService;
    private final TodoRepository todoRepository;
    private final SectionRepository sectionRepository;
    private final AuthService authService;
    private final ProjectAccessService projectAccessService;
    private final AuditService auditService;
    private final WorkflowStatusService workflowStatusService;

    public ProjectService(
            TodoService todoService,
            TodoRepository todoRepository,
            SectionRepository sectionRepository,
            AuthService authService,
            ProjectAccessService projectAccessService,
            AuditService auditService,
            WorkflowStatusService workflowStatusService) {
        this.todoService = todoService;
        this.todoRepository = todoRepository;
        this.sectionRepository = sectionRepository;
        this.authService = authService;
        this.projectAccessService = projectAccessService;
        this.auditService = auditService;
        this.workflowStatusService = workflowStatusService;
    }

    public List<ProjectSummaryResponse> listProjects(String tenantId, String username) {
        boolean canManage = canManage(username, tenantId);
        boolean canArchive = authService.hasPermission(username, tenantId, Permission.DELETE_PROJECT);
        return projectAccessService.listAccessibleProjectNames(tenantId, username).stream()
                .map(name -> summary(name, tenantId, canManage, canArchive))
                .toList();
    }

    public ProjectSettingsResponse getSettings(String name, String tenantId, String username) {
        requireProject(name, tenantId, username);
        Section section = sectionRepository.findByTenantIdAndName(tenantId, name)
                .orElseGet(() -> new Section(tenantId, name));
        return settings(section, tenantId, canManage(username, tenantId),
                authService.hasPermission(username, tenantId, Permission.DELETE_PROJECT));
    }

    public ProjectSettingsResponse updateSettings(
            String currentName,
            ProjectSettingsRequest request,
            String tenantId,
            String username) {
        requireProject(currentName, tenantId, username);
        String updatedName = request.name().trim();
        if (!currentName.equals(updatedName)) {
            todoService.updateSection(currentName, updatedName, tenantId, username);
            projectAccessService.renameProjectAssignments(tenantId, currentName, updatedName);
        }

        Section section = sectionRepository.findByTenantIdAndName(tenantId, updatedName)
                .orElseGet(() -> new Section(tenantId, updatedName));
        section.setDescription(request.description() == null ? "" : request.description().trim());
        section.setIcon(request.icon() == null || request.icon().isBlank() ? section.getIcon() : request.icon());
        sectionRepository.save(section);
        auditService.log(username, tenantId, "UPDATE", "Project", updatedName, "Updated project settings");

        return settings(section, tenantId, canManage(username, tenantId),
                authService.hasPermission(username, tenantId, Permission.DELETE_PROJECT));
    }

    public boolean canManage(String username, String tenantId) {
        return authService.hasPermission(username, tenantId, Permission.ADD_SECTION);
    }

    public void archiveProject(String name, String tenantId, String username) {
        requireProject(name, tenantId, username);
        Section section = sectionRepository.findByTenantIdAndName(tenantId, name)
                .orElseGet(() -> new Section(tenantId, name));
        section.setArchived(true);
        sectionRepository.save(section);
        auditService.log(username, tenantId, "ARCHIVE", "Project", name, "Archived project without deleting its tickets");
    }

    public void requireProject(String name, String tenantId, String username) {
        if (!projectAccessService.canAccessProject(tenantId, username, name)) {
            throw new IllegalArgumentException("Project not found");
        }
    }

    private ProjectSummaryResponse summary(String name, String tenantId, boolean canManage, boolean canArchive) {
        Section section = sectionRepository.findByTenantIdAndName(tenantId, name).orElse(null);
        return new ProjectSummaryResponse(
                name,
                section == null || section.getDescription() == null ? "" : section.getDescription(),
                section == null ? "grid" : section.getIcon(),
                todoRepository.countByTenantIdAndSection(tenantId, name),
                completedCount(tenantId, name),
                canManage,
                canArchive);
    }

    private ProjectSettingsResponse settings(Section section, String tenantId, boolean canManage, boolean canArchive) {
        return new ProjectSettingsResponse(
                section.getName(),
                section.getDescription() == null ? "" : section.getDescription(),
                section.getIcon(),
                todoRepository.countByTenantIdAndSection(tenantId, section.getName()),
                completedCount(tenantId, section.getName()),
                canManage,
                canArchive);
    }

    private long completedCount(String tenantId, String name) {
        return workflowStatusService.list(tenantId).stream()
                .filter(com.example.todolist.model.WorkflowStatus::isCompleted)
                .mapToLong(status -> todoRepository.countByTenantIdAndSectionAndStatus(tenantId, name, status.getKey()))
                .sum();
    }
}
