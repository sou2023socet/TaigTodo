package com.example.todolist.dto;

public record ProjectSummaryResponse(
        String name,
        String description,
        String icon,
        long ticketCount,
        long completedCount,
        boolean canManageSettings,
        boolean canArchive) {
}
