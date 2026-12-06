package com.example.todolist.dto;

import java.util.Set;

public record ProjectMembershipResponse(String username, Set<String> projectNames) {
}
