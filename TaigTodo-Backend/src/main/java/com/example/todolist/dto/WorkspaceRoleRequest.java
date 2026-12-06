package com.example.todolist.dto;

import com.example.todolist.model.Permission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record WorkspaceRoleRequest(
        @NotBlank @Size(min = 2, max = 40) String name,
        Set<Permission> permissions,
        Set<@Size(max = 40) String> statusPermissions) {
}
