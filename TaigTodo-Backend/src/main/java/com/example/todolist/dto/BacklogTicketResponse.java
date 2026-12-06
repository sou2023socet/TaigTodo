package com.example.todolist.dto;

import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;

import java.time.Instant;

public record BacklogTicketResponse(
        String id,
        String topic,
        String status,
        Priority priority,
        TicketType ticketType,
        String assigneeUsername,
        Instant createdAt) {
}
