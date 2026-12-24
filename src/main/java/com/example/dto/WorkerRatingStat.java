package com.example.dto;

/**
 * 评分聚合查询的轻量结果（供 OrderReviewMapper 的聚合 SQL 直接映射，避免加载评价明细）。
 *
 * @param workerId 维修员用户 id
 * @param reviewCount 评价数
 * @param averageRating 平均评分
 */
public record WorkerRatingStat(long workerId, long reviewCount, double averageRating) {}
