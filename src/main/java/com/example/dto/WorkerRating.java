package com.example.dto;

import java.util.List;

public record WorkerRating(long workerId, String name, long reviewCount, double averageRating,
                           List<String> skills, String skillNote) {}