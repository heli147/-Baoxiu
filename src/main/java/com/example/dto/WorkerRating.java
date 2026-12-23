package com.example.dto;

import java.util.List;

public record WorkerRating(long workerId, long reviewCount, double averageRating,
                           List<String> skills, String skillNote) {}