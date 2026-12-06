package com.example.todolist.dto;

import com.example.todolist.model.Permission;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

public class RoleRequest {
    @NotNull
    private String role;
    private Set<Permission> permissions;
    private Set<Permission> deniedPermissions;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Set<Permission> getPermissions() { return permissions; }
    public void setPermissions(Set<Permission> permissions) { this.permissions = permissions; }
    public Set<Permission> getDeniedPermissions() { return deniedPermissions; }
    public void setDeniedPermissions(Set<Permission> deniedPermissions) { this.deniedPermissions = deniedPermissions; }
}
