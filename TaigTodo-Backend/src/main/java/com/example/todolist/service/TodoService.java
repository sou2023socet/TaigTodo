package com.example.todolist.service;

import com.example.todolist.dto.TodoRequest;
import com.example.todolist.model.Todo;
import com.example.todolist.repository.TodoRepository;
import com.example.todolist.repository.SectionRepository;
import com.example.todolist.repository.TodoSearchRepository;
import com.example.todolist.repository.TodoSectionNameRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import com.example.todolist.model.Priority;
import com.example.todolist.model.TicketType;

import java.util.ArrayList;
import java.util.List;

@Service
public class TodoService {

    private final TodoRepository todoRepository;
    private final SectionRepository sectionRepository;
    private final AuditService auditService;
    private final TodoSearchRepository todoSearchRepository;
    private final TodoSectionNameRepository todoSectionNameRepository;
    private final WorkflowStatusService workflowStatusService;

    public TodoService(TodoRepository todoRepository, SectionRepository sectionRepository, AuditService auditService,
                       TodoSearchRepository todoSearchRepository, TodoSectionNameRepository todoSectionNameRepository,
                       WorkflowStatusService workflowStatusService) {
        this.todoRepository = todoRepository;
        this.sectionRepository = sectionRepository;
        this.auditService = auditService;
        this.todoSearchRepository = todoSearchRepository;
        this.todoSectionNameRepository = todoSectionNameRepository;
        this.workflowStatusService = workflowStatusService;
    }

    // ========== TODO CRUD Operations ==========

    public Page<Todo> getAllTodos(String tenantId, Pageable pageable) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        return todoRepository.findByTenantId(tenantId, pageable);
    }

    public Page<Todo> getAllTodos(String tenantId, Pageable pageable, List<String> allowedSections) {
        return searchTodos(tenantId, null, null, null, null, null, null, pageable, allowedSections);
    }

    public Page<Todo> searchTodos(String tenantId, String section, String status, Priority priority,
                                  TicketType ticketType, String assignee, String search, Pageable pageable) {
        return searchTodos(tenantId, section, status, priority, ticketType, assignee, search, pageable, null);
    }

    public Page<Todo> searchTodos(String tenantId, String section, String status, Priority priority,
                                  TicketType ticketType, String assignee, String search, Pageable pageable,
                                  List<String> allowedSections) {
        return todoSearchRepository.search(tenantId, section, status, priority, ticketType,
                assignee, search, pageable, allowedSections);
    }

    public Todo getTodoById(String id, String tenantId) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Todo ID cannot be null or empty");
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        return todoRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Todo not found for tenant"));
    }

    public Todo createTodo(TodoRequest request, String tenantId, String username) {
        validateTodoRequest(request);
        workflowStatusService.requireStatus(tenantId, request.getStatus());
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        
        Todo todo = new Todo();
        applyRequestToTodo(todo, request);
        todo.setTenantId(tenantId);
        Todo saved = todoRepository.save(todo);
        auditService.log(username, tenantId, "CREATE", "Todo", saved.getId(), "Created new todo: " + request.getTopic());
        return saved;
    }

    public Todo updateTodo(String id, TodoRequest request, String tenantId, String username) {
        validateTodoRequest(request);
        workflowStatusService.requireStatus(tenantId, request.getStatus());
        Todo existing = getTodoById(id, tenantId);
        applyRequestToTodo(existing, request);
        Todo saved = todoRepository.save(existing);
        auditService.log(username, tenantId, "UPDATE", "Todo", saved.getId(), "Updated todo: " + request.getTopic());
        return saved;
    }

    public void renameAssignee(String tenantId, String previousUsername, String newUsername) {
        List<Todo> assignedTodos = todoRepository.findByTenantId(tenantId).stream()
                .filter(todo -> previousUsername.equals(todo.getAssigneeUsername()))
                .toList();
        assignedTodos.forEach(todo -> todo.setAssigneeUsername(newUsername));
        if (!assignedTodos.isEmpty()) {
            todoRepository.saveAll(assignedTodos);
        }
    }

    public Todo updateTodoStatus(String id, String status, String tenantId, String username) {
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Todo status cannot be null");
        }
        Todo todo = getTodoById(id, tenantId);
        workflowStatusService.requireStatus(tenantId, status);
        String previousStatus = todo.getStatus();
        todo.setStatus(status);
        Todo saved = todoRepository.save(todo);
        auditService.log(username, tenantId, "UPDATE", "Todo", saved.getId(),
                "Changed todo status from " + previousStatus + " to " + status);
        return saved;
    }

    private void applyRequestToTodo(Todo todo, TodoRequest request) {
        todo.setTopic(request.getTopic());
        todo.setSummaryPoints(request.getSummaryPoints());
        todo.setStatus(request.getStatus());
        todo.setPriority(request.getPriority());
        todo.setSection(request.getSection());
        todo.setTicketType(request.getTicketType());
        todo.setAssigneeUsername(request.getAssigneeUsername());
    }

    private void validateTodoRequest(TodoRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Todo request cannot be null");
        }
        if (request.getTopic() == null || request.getTopic().isBlank()) {
            throw new IllegalArgumentException("Todo topic cannot be null or empty");
        }
        if (request.getSection() == null || request.getSection().isBlank()) {
            throw new IllegalArgumentException("Section cannot be null or empty");
        }
    }

    public void deleteTodo(String id, String tenantId, String username) {
        Todo todo = getTodoById(id, tenantId);
        todoRepository.delete(todo);
        auditService.log(username, tenantId, "DELETE", "Todo", todo.getId(), "Deleted todo: " + todo.getTopic());
    }

    // ========== SECTION Operations ==========

    public List<String> getSections(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        List<String> sections = new ArrayList<>();
        List<String> archivedSections = sectionRepository.findByTenantId(tenantId).stream()
                .filter(com.example.todolist.model.Section::isArchived)
                .map(com.example.todolist.model.Section::getName)
                .toList();
        todoSectionNameRepository.findDistinctSectionNames(tenantId).stream()
                .filter(name -> !archivedSections.contains(name))
                .filter(name -> name != null && !sections.contains(name))
                .forEach(sections::add);
        sectionRepository.findByTenantId(tenantId).stream()
                .filter(section -> !section.isArchived())
                .map(com.example.todolist.model.Section::getName)
                .filter(name -> !sections.contains(name))
                .forEach(sections::add);
        return sections;
    }

    public Page<Todo> getTodosBySection(String tenantId, String section, Pageable pageable) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        if (section == null || section.isBlank()) {
            throw new IllegalArgumentException("Section cannot be null or empty");
        }
        return todoRepository.findByTenantIdAndSection(tenantId, section, pageable);
    }

    public String createSection(String sectionName, String tenantId, String username) {
        if (sectionName == null || sectionName.isBlank()) {
            throw new IllegalArgumentException("Section name cannot be null or empty");
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        
        // Check if section already exists
        List<String> existingSections = getSections(tenantId);
        if (existingSections.contains(sectionName)) {
            throw new IllegalArgumentException("Section already exists: " + sectionName);
        }

        sectionRepository.save(new com.example.todolist.model.Section(tenantId, sectionName));
        auditService.log(username, tenantId, "CREATE", "Section", sectionName, "Created new section");
        return sectionName;
    }

    public String updateSection(String oldSectionName, String newSectionName, String tenantId, String username) {
        if (oldSectionName == null || oldSectionName.isBlank()) {
            throw new IllegalArgumentException("Old section name cannot be null or empty");
        }
        if (newSectionName == null || newSectionName.isBlank()) {
            throw new IllegalArgumentException("New section name cannot be null or empty");
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        
        // Verify old section exists
        List<String> existingSections = getSections(tenantId);
        if (!existingSections.contains(oldSectionName)) {
            throw new IllegalArgumentException("Section not found: " + oldSectionName);
        }
        
        // Check if new section name already exists
        if (!oldSectionName.equals(newSectionName) && existingSections.contains(newSectionName)) {
            throw new IllegalArgumentException("Section already exists: " + newSectionName);
        }
        
        // Update all todos in this section
        Page<Todo> todosInSection = todoRepository.findByTenantIdAndSection(tenantId, oldSectionName, org.springframework.data.domain.Pageable.unpaged());
        for (Todo todo : todosInSection.getContent()) {
            todo.setSection(newSectionName);
            todoRepository.save(todo);
        }
        sectionRepository.findByTenantIdAndName(tenantId, oldSectionName).ifPresent(section -> {
            section.setName(newSectionName);
            sectionRepository.save(section);
        });
        
        auditService.log(username, tenantId, "UPDATE", "Section", newSectionName, "Renamed section from " + oldSectionName + " to " + newSectionName);
        return newSectionName;
    }

    public void deleteSection(String sectionName, String tenantId, String username) {
        if (sectionName == null || sectionName.isBlank()) {
            throw new IllegalArgumentException("Section name cannot be null or empty");
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        
        // Verify section exists
        List<String> existingSections = getSections(tenantId);
        if (!existingSections.contains(sectionName)) {
            throw new IllegalArgumentException("Section not found: " + sectionName);
        }
        
        // Delete all todos in this section
        long deletedCount = todoRepository.deleteByTenantIdAndSection(tenantId, sectionName);
        sectionRepository.deleteByTenantIdAndName(tenantId, sectionName);
        
        auditService.log(username, tenantId, "DELETE", "Section", sectionName, "Deleted section and " + deletedCount + " associated todos");
    }

    public long getSectionTodoCount(String tenantId, String section) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty");
        }
        if (section == null || section.isBlank()) {
            throw new IllegalArgumentException("Section cannot be null or empty");
        }
        return todoRepository.countByTenantIdAndSection(tenantId, section);
    }
}
