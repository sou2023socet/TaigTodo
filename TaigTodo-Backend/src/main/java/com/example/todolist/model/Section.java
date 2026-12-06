package com.example.todolist.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Document(collection = "sections")
@CompoundIndex(name = "tenant_section_unique", def = "{'tenantId': 1, 'name': 1}", unique = true)
@Entity
@Table(name = "sections", uniqueConstraints = @UniqueConstraint(
        name = "uk_sections_tenant_name", columnNames = {"tenant_id", "name"}))
public class Section {

    @Id
    @jakarta.persistence.Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;
    private String name;
    private String description;
    private String icon = "grid";
    private boolean archived;

    public Section() {
    }

    public Section(String tenantId, String name) {
        this.tenantId = tenantId;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getIcon() { return icon == null || icon.isBlank() ? "grid" : icon; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }

    public void setId(String id) {
        this.id = id;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }
}
