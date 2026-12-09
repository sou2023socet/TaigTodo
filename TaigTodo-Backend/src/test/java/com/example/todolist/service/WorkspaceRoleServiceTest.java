package com.example.todolist.service;

import com.example.todolist.model.Permission;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.WorkflowStatus;
import com.example.todolist.model.WorkspaceRole;
import com.example.todolist.repository.UserRepository;
import com.example.todolist.repository.WorkspaceRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkspaceRoleServiceTest {
    @Mock private WorkspaceRoleRepository roleRepository;
    @Mock private UserRepository userRepository;
    @Mock private WorkflowStatusService workflowStatusService;

    private WorkspaceRoleService service;
    private WorkspaceRole role;

    @BeforeEach
    void setUp() {
        service = new WorkspaceRoleService(roleRepository, userRepository, workflowStatusService);
        role = new WorkspaceRole();
        role.setTenantId("tenant-a");
        role.setName("DEVELOPER");
        role.setPermissions(Set.of(Permission.CREATE_TICKET, Permission.EDIT_TICKET));
        role.setStatusPermissions(Set.of("OPEN"));
        when(roleRepository.findByTenantIdOrderByNameAsc("tenant-a")).thenReturn(List.of(role));
        when(roleRepository.findByTenantIdAndName("tenant-a", "DEVELOPER")).thenReturn(Optional.of(role));
    }

    @Test
    void explicitDenialsOverrideRoleGrantsAndExplicitAllowsAreAdded() {
        UserAccount member = member();
        member.setPermissions(Set.of(Permission.DELETE_TICKET));
        member.setDeniedPermissions(Set.of(Permission.CREATE_TICKET));

        assertThat(service.effectivePermissions(member))
                .containsExactlyInAnyOrder(Permission.EDIT_TICKET, Permission.DELETE_TICKET);
    }

    @Test
    void statusChangesRequireBothThePermissionAndAnAllowedRoleStatus() {
        UserAccount member = member();
        WorkflowStatus open = status("OPEN", false);
        WorkflowStatus inProgress = status("IN_PROGRESS", false);
        WorkflowStatus completed = status("COMPLETED", true);
        when(workflowStatusService.requireStatus("tenant-a", "OPEN")).thenReturn(open);
        when(workflowStatusService.requireStatus("tenant-a", "IN_PROGRESS")).thenReturn(inProgress);
        when(workflowStatusService.requireStatus("tenant-a", "COMPLETED")).thenReturn(completed);

        assertThat(service.canChangeStatus(member, "OPEN")).isTrue();
        assertThat(service.canChangeStatus(member, "IN_PROGRESS")).isFalse();
        assertThat(service.canChangeStatus(member, "COMPLETED")).isFalse();
    }

    @Test
    void ticketCreationMayStartInInitialStatusButOtherStatusesRequireTransitionPermission() {
        UserAccount member = member();
        WorkflowStatus open = status("OPEN", false);
        WorkflowStatus inProgress = status("IN_PROGRESS", false);
        WorkflowStatus completed = status("COMPLETED", true);
        when(workflowStatusService.list("tenant-a")).thenReturn(List.of(open, inProgress, completed));

        assertThat(service.canCreateAtStatus(member, "OPEN")).isTrue();
        assertThat(service.canCreateAtStatus(member, "IN_PROGRESS")).isFalse();
        assertThat(service.canCreateAtStatus(member, "COMPLETED")).isFalse();

        role.setStatusPermissions(Set.of("OPEN", "COMPLETED"));
        member.setPermissions(Set.of(Permission.CLOSE_TICKET));
        member.setDeniedPermissions(Set.of(Permission.CLOSE_TICKET));
        assertThat(service.canCreateAtStatus(member, "COMPLETED")).isFalse();

        member.setDeniedPermissions(Set.of());
        assertThat(service.canCreateAtStatus(member, "COMPLETED")).isTrue();
    }

    private UserAccount member() {
        UserAccount member = new UserAccount();
        member.setTenantId("tenant-a");
        member.setRole("DEVELOPER");
        member.setPermissions(Set.of());
        member.setDeniedPermissions(Set.of());
        return member;
    }

    private WorkflowStatus status(String key, boolean completed) {
        WorkflowStatus status = new WorkflowStatus();
        status.setTenantId("tenant-a");
        status.setKey(key);
        status.setCompleted(completed);
        return status;
    }
}
