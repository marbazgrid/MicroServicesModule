package com.devboard.task.dto;

import lombok.Data;

/** DTO matching the response shape from user-service GET /api/users/{id} */
@Data
public class UserResponse {
    private Long id;
    private String username;
    private String email;
    private String role;
}
