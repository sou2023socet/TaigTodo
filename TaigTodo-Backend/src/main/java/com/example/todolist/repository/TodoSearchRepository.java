package com.example.todolist.repository;

import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;
import com.example.todolist.model.Todo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TodoSearchRepository {
    Page<Todo> search(
            String tenantId,
            String section,
            String status,
            Priority priority,
            TicketType ticketType,
            String assignee,
            String search,
            Pageable pageable,
            List<String> allowedSections);
}
