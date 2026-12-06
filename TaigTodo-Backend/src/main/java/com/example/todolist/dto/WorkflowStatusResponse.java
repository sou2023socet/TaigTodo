package com.example.todolist.dto;

public record WorkflowStatusResponse(String key, String label, String color, int position, boolean completed) {
}
