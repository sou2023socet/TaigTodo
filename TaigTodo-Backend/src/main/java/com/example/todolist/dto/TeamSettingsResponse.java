package com.example.todolist.dto;

import com.example.todolist.model.Permission;

import java.util.List;
import java.util.Set;

public record TeamSettingsResponse(
        String username,
        String role,
        Set<Permission> permissions,
        Set<Permission> basePermissions,
        boolean canManageMembers,
        boolean canAssignRoles,
        boolean canManageRoles,
        boolean canManageStatuses,
        List<MemberResponse> members) {
}
