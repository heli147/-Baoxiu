package com.example.dto;

import java.util.List;

public record ProfileResponse(long userId, String username, String role, String displayName,
                              List<String> skills, String skillNote) {}