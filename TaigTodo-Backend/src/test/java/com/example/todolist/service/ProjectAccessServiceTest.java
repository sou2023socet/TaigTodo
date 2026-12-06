package com.example.todolist.service;

import com.example.todolist.model.UserAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectAccessServiceTest {
    @Mock private AuthService authService;
    @Mock private TodoService todoService;

    private ProjectAccessEncryptionService encryptionService;
    private ProjectAccessService projectAccessService;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        java.util.Arrays.fill(key, (byte) 9);
        encryptionService = new ProjectAccessEncryptionService(
                Base64.getEncoder().encodeToString(key), new com.fasterxml.jackson.databind.ObjectMapper());
        projectAccessService = new ProjectAccessService(authService, todoService, encryptionService);
        when(todoService.getSections("tenant-a")).thenReturn(List.of("Atlas", "Roadmap"));
    }

    @Test
    void employeeSeesOnlyExplicitlyAssignedActiveProjects() {
        UserAccount employee = member("employee", "DEVELOPER");
        employee.setEncryptedProjectNames(encryptionService.encrypt(
                "tenant-a", "employee", Set.of("Atlas", "Archived")));
        when(authService.findByUsernameOrEmailAndTenantId("employee", "tenant-a")).thenReturn(employee);

        assertEquals(List.of("Atlas"), projectAccessService.listAccessibleProjectNames("tenant-a", "employee"));
        assertTrue(projectAccessService.canAccessProject("tenant-a", "employee", "Atlas"));
        assertFalse(projectAccessService.canAccessProject("tenant-a", "employee", "Roadmap"));
    }

    @Test
    void existingEmployeeWithoutAssignmentsHasNoProjectAccess() {
        UserAccount employee = member("employee", "DEVELOPER");
        when(authService.findByUsernameOrEmailAndTenantId("employee", "tenant-a")).thenReturn(employee);

        assertTrue(projectAccessService.listAccessibleProjectNames("tenant-a", "employee").isEmpty());
        assertFalse(projectAccessService.canAccessProject("tenant-a", "employee", "Atlas"));
    }

    @Test
    void ownersAndAdminsCanAccessEveryActiveProject() {
        UserAccount admin = member("admin", "ADMIN");
        UserAccount owner = member("owner", "OWNER");
        when(authService.findByUsernameOrEmailAndTenantId("admin", "tenant-a")).thenReturn(admin);
        when(authService.findByUsernameOrEmailAndTenantId("owner", "tenant-a")).thenReturn(owner);

        assertEquals(List.of("Atlas", "Roadmap"), projectAccessService.listAccessibleProjectNames("tenant-a", "admin"));
        assertTrue(projectAccessService.canAccessProject("tenant-a", "admin", "Roadmap"));
        assertEquals(List.of("Atlas", "Roadmap"), projectAccessService.listAccessibleProjectNames("tenant-a", "owner"));
    }

    @Test
    void rejectsProjectsOutsideTheTenantBeforeSavingAssignments() {
        UserAccount employee = member("employee", "DEVELOPER");

        assertThrows(IllegalArgumentException.class,
                () -> projectAccessService.replaceAssignedProjects("tenant-a", "employee", Set.of("Other tenant project")));

        verify(authService, never()).saveMember(employee);
    }

    @Test
    void replacesAndEncryptsMemberAssignments() {
        UserAccount employee = member("employee", "DEVELOPER");
        employee.setEncryptedProjectNames(encryptionService.encrypt(
                "tenant-a", "employee", Set.of("Roadmap")));
        when(authService.findByUsernameOrEmailAndTenantId("employee", "tenant-a")).thenReturn(employee);
        when(authService.saveMember(employee)).thenReturn(employee);

        Set<String> assigned = projectAccessService.replaceAssignedProjects(
                "tenant-a", "employee", Set.of("Atlas"));

        assertEquals(Set.of("Atlas"), assigned);
        assertEquals(Set.of("Atlas"), encryptionService.decrypt(
                "tenant-a", "employee", employee.getEncryptedProjectNames()));
        verify(authService).saveMember(employee);
    }

    @Test
    void employeeCanBeAssignedToMultipleProjectsInTheSameTenant() {
        UserAccount employee = member("employee", "DEVELOPER");
        when(authService.findByUsernameOrEmailAndTenantId("employee", "tenant-a")).thenReturn(employee);
        when(authService.saveMember(employee)).thenReturn(employee);

        projectAccessService.replaceAssignedProjects(
                "tenant-a", "employee", Set.of("Atlas", "Roadmap"));

        assertEquals(List.of("Atlas", "Roadmap"),
                projectAccessService.listAccessibleProjectNames("tenant-a", "employee"));
    }

    private UserAccount member(String username, String role) {
        UserAccount member = new UserAccount(username, "password", "tenant-a", username + "@example.com");
        member.setRole(role);
        return member;
    }
}
