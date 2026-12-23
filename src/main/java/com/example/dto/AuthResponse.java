package com.example.dto;

public record AuthResponse(String token, long userId, String username, String role, String displayName) {}