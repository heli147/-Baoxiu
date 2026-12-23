package com.example.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AdminUserView(long id, String username, String role, String displayName,
                            boolean enabled, LocalDateTime createdAt,
                            List<String> skills, String skillNote) {}