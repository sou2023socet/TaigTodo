package com.example.todolist.dto;

import com.example.todolist.model.Permission;
import com.example.todolist.model.AccountStatus;
import java.util.Set;

public record MemberResponse(
        String username,
        String name,
        String emailAddress,
        String role,
        Set<Permission> basePermissions,
        Set<Permission> permissions,
        Set<Permission> deniedPermissions,
        Set<Permission> effectivePermissions,
        AccountStatus accountStatus,
        String avatarUrl) {
}
