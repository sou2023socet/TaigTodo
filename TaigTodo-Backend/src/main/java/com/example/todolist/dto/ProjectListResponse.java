package com.example.todolist.dto;

import java.util.List;

public record ProjectListResponse(List<ProjectSummaryResponse> projects, boolean canCreateProjects) {
}
