package com.example.dto;

import java.util.List;

// 管理员数据看板：概览 + 近 7 天新增趋势 + 类别分布 + 维修员排行 + 平均处理时长。
public record AdminDashboard(AdminOverview overview,
                             List<DayStat> daily,
                             List<CategoryStat> categories,
                             List<WorkerStat> workerRanks,
                             double avgHandleHours) {
    public record DayStat(String date, String label, long count) {}
    public record CategoryStat(String category, long count) {}
    public record WorkerStat(long workerId, String name, long doneCount,
                             double averageRating, long reviewCount) {}
}