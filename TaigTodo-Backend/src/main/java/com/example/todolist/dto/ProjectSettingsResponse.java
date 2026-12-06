package com.example.todolist.dto;

public record ProjectSettingsResponse(
        String name,
        String description,
        String icon,
        long ticketCount,
        long completedCount,
        boolean canManageSettings,
        boolean canArchive) {
}
