package com.example.dto;

public record AdminOverview(long totalOrders, long open, long assigned, long inProgress, long done, long cancelled,
                            long totalUsers, long students, long workers, long admins,
                            long totalReviews, double averageRating) {}