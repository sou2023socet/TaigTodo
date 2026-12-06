package com.example.todolist.dto;

import com.example.todolist.model.Permission;

import java.util.Set;

public record WorkspaceRoleResponse(
        String name,
        Set<Permission> permissions,
        Set<String> statusPermissions,
        boolean system) {
}
