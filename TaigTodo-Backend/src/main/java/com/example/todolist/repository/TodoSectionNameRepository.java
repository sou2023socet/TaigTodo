package com.example.todolist.repository;

import java.util.List;

public interface TodoSectionNameRepository {
    List<String> findDistinctSectionNames(String tenantId);
}
