package com.example.dto;

import java.util.List;

/**
 * 维修员评分榜条目。
 *
 * @param reviewCount 收到的评价总数
 * @param averageRating 平均评分（0 表示暂无评价）
 * @param skills 擅长类别
 * @param skillNote 擅长补充说明
 */
public record WorkerRating(long workerId, String name, long reviewCount, double averageRating,
                           List<String> skills, String skillNote) {}
