package com.example.todolist.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Set;

@Document(collection = "workspace_roles")
@CompoundIndex(name = "tenant_role_unique", def = "{'tenantId': 1, 'name': 1}", unique = true)
@Entity
@Table(name = "workspace_roles", uniqueConstraints = @UniqueConstraint(
        name = "uk_workspace_roles_tenant_name", columnNames = {"tenant_id", "name"}))
public class WorkspaceRole {
    @Id
    @jakarta.persistence.Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Column(name = "tenant_id", nullable = false)
    private String tenantId;
    private String name;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "workspace_role_permissions", joinColumns = @JoinColumn(name = "role_id"))
    @Enumerated(EnumType.STRING)
    private Set<Permission> permissions;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "workspace_role_status_permissions", joinColumns = @JoinColumn(name = "role_id"))
    private Set<String> statusPermissions;
    private boolean system;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Set<Permission> getPermissions() { return permissions; }
    public void setPermissions(Set<Permission> permissions) { this.permissions = permissions; }
    public Set<String> getStatusPermissions() { return statusPermissions; }
    public void setStatusPermissions(Set<String> statusPermissions) { this.statusPermissions = statusPermissions; }
    public boolean isSystem() { return system; }
    public void setSystem(boolean system) { this.system = system; }
}
