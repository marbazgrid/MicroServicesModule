package com.devboard.task.dto;

import com.devboard.task.entity.Priority;
import com.devboard.task.entity.TaskStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {
    private Long id;
    private String title;
    private String description;
    private TaskStatus status;
    private Priority priority;
    private Long assigneeId;
    private String assigneeUsername;  // Populated from user-service call
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
