package com.devboard.task.controller;

import com.devboard.task.dto.CreateTaskRequest;
import com.devboard.task.dto.TaskResponse;
import com.devboard.task.dto.UpdateTaskRequest;
import com.devboard.task.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
@Slf4j
public class TaskController {

    private final TaskService taskService;

    /**
     * GET /api/tasks — Returns all tasks (paginated). Accessible by USER and ADMIN.
     */
    @GetMapping
    public ResponseEntity<Page<TaskResponse>> getAllTasks(
            @PageableDefault(size = 10, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(taskService.getAllTasks(pageable));
    }

    /**
     * GET /api/tasks/my — Returns tasks created by the authenticated user.
     */
    @GetMapping("/my")
    public ResponseEntity<Page<TaskResponse>> getMyTasks(
            @AuthenticationPrincipal String username,
            @PageableDefault(size = 10, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(taskService.getMyTasks(username, pageable));
    }

    /**
     * GET /api/tasks/{id} — Get task by ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getTaskById(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.getTaskById(id));
    }

    /**
     * POST /api/tasks — Create a new task.
     * Validates assignee existence via user-service before creating.
     */
    @PostMapping
    public ResponseEntity<TaskResponse> createTask(
            @Valid @RequestBody CreateTaskRequest request,
            @AuthenticationPrincipal String username,
            @RequestHeader("Authorization") String authToken) {
        log.info("Creating task for user: {}", username);
        TaskResponse created = taskService.createTask(request, username, authToken);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * PUT /api/tasks/{id} — Update a task.
     * Only the task owner or an ADMIN can update.
     */
    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTaskRequest request,
            @AuthenticationPrincipal String username,
            @RequestHeader(value = "X-Role", defaultValue = "USER") String role,
            @RequestHeader("Authorization") String authToken) {
        return ResponseEntity.ok(taskService.updateTask(id, request, username, role, authToken));
    }

    /**
     * DELETE /api/tasks/{id} — Delete a task.
     * Only the task owner or an ADMIN can delete.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable Long id,
            @AuthenticationPrincipal String username,
            @RequestHeader(value = "X-Role", defaultValue = "USER") String role) {
        taskService.deleteTask(id, username, role);
        return ResponseEntity.noContent().build();
    }
}
