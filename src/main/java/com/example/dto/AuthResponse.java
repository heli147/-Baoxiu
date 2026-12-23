package com.example.dto;

import java.util.List;

public record AuthResponse(String token, long userId, String username, String role,
                           String displayName, List<String> skills, String skillNote) {}