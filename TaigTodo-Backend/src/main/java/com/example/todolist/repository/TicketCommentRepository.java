package com.example.todolist.repository;

import com.example.todolist.model.TicketComment;
import java.util.List;

public interface TicketCommentRepository extends StoreRepository<TicketComment> {
    List<TicketComment> findByTenantIdAndTicketIdOrderByCreatedAtAsc(String tenantId, String ticketId);
}
