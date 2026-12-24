package com.example.dto;

import java.util.List;

/**
 * 管理员数据看板的一次性聚合结果。
 *
 * @param overview       顶部概览指标（总数、各状态数量等）
 * @param daily          近 7 天每日新增工单数，用于画趋势折线
 * @param categories     按故障类别统计的工单数，用于画占比饼图
 * @param workerRanks    维修员排行，按完成单量与评分综合排序
 * @param avgHandleHours 已完成工单的平均处理时长（小时），无数据时为 0
 */
public record AdminDashboard(AdminOverview overview,
                             List<DayStat> daily,
                             List<CategoryStat> categories,
                             List<WorkerStat> workerRanks,
                             double avgHandleHours) {

    /**
     * 某一天的新增量。
     *
     * @param date  日期（ISO 格式 yyyy-MM-dd）
     * @param label 图表横轴展示用的短标签，如 12-18
     * @param count 当天新建工单数
     */
    public record DayStat(String date, String label, long count) {}

    /**
     * 某个故障类别的工单数。
     *
     * @param category 类别枚举名，如 PLUMBING
     * @param count    该类别下的工单总数
     */
    public record CategoryStat(String category, long count) {}

    /**
     * 维修员排行中的一行。
     *
     * @param workerId      维修员用户 id
     * @param name          展示名
     * @param doneCount     已完成工单数
     * @param averageRating 平均评分，保留一位小数；无评价时为 0
     * @param reviewCount   评价条数
     */
    public record WorkerStat(long workerId, String name, long doneCount,
                             double averageRating, long reviewCount) {}
}