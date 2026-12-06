package com.example.todolist.dto;

import com.example.todolist.model.Permission;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public class CreateMemberRequest {
    @NotBlank @Size(max = 100)
    private String name;
    @NotBlank @Email
    private String emailAddress;
    @NotBlank @Size(min = 3, max = 100)
    private String username;
    @NotBlank @Size(min = 3, max = 100)
    private String tenantId;
    @NotBlank @Size(min = 8, max = 128)
    private String password;
    @NotNull
    private String role;
    private Set<Permission> permissions;
    @Size(max = 1000)
    private Set<@NotBlank @Size(max = 100) String> projectNames;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmailAddress() { return emailAddress; }
    public void setEmailAddress(String emailAddress) { this.emailAddress = emailAddress; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Set<Permission> getPermissions() { return permissions; }
    public void setPermissions(Set<Permission> permissions) { this.permissions = permissions; }
    public Set<String> getProjectNames() { return projectNames; }
    public void setProjectNames(Set<String> projectNames) { this.projectNames = projectNames; }
}
