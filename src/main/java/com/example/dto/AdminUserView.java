package com.example.dto;

import java.time.LocalDateTime;

public record AdminUserView(long id, String username, String role, String displayName,
                            boolean enabled, LocalDateTime createdAt) {}