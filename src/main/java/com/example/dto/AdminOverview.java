package com.example.dto;

/**
 * 管理员平台概览：各状态工单数、各类账号数与评价统计。
 *
 * @param totalOrders 工单总数
 * @param open 待接单（OPEN）数量
 * @param assigned 已接单（ASSIGNED）数量
 * @param inProgress 维修中（IN_PROGRESS）数量
 * @param done 已完成（DONE）数量
 * @param cancelled 已取消（CANCELLED）数量
 * @param totalUsers 账号总数
 * @param students 学生账号数
 * @param workers 维修员账号数
 * @param admins 管理员账号数
 * @param totalReviews 评价总数
 * @param averageRating 平均评分
 */
public record AdminOverview(long totalOrders, long open, long assigned, long inProgress, long done, long cancelled,
                            long totalUsers, long students, long workers, long admins,
                            long totalReviews, double averageRating) {}
