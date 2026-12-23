package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.dto.AdminOverview;
import com.example.dto.AdminUserView;
import com.example.entity.AppUser;
import com.example.entity.WorkOrder;
import com.example.mapper.AppUserMapper;
import com.example.mapper.OrderMapper;
import com.example.mapper.OrderReviewMapper;
import com.example.security.AuthService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

// 管理员后台：平台概览、全部工单（可按状态/类别筛选）、账号列表与启用/禁用。
@Service
public class AdminService {
    private final AuthService auth;
    private final OrderMapper orderMapper;
    private final OrderReviewMapper reviewMapper;
    private final AppUserMapper userMapper;

    public AdminService(AuthService auth, OrderMapper orderMapper,
                        OrderReviewMapper reviewMapper, AppUserMapper userMapper) {
        this.auth = auth;
        this.orderMapper = orderMapper;
        this.reviewMapper = reviewMapper;
        this.userMapper = userMapper;
    }

    // 概览全部使用数据库聚合（GROUP BY / COUNT / AVG），不再把整表数据加载进内存。
    public AdminOverview overview(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.ADMIN);

        Map<String, Long> orderCounts = toCountMap(orderMapper.countGroupByStatus(), "status");
        Map<String, Long> userCounts = toCountMap(
            userMapper.selectMaps(new QueryWrapper<AppUser>().select("role", "COUNT(*) AS cnt").groupBy("role")),
            "role");

        Map<String, Object> reviewStats = reviewMapper.reviewSummary();
        long totalReviews = number(reviewStats, "total").longValue();
        double avg = totalReviews == 0 ? 0.0 : number(reviewStats, "avgRating").doubleValue();

        long open = orderCounts.getOrDefault("OPEN", 0L);
        long assigned = orderCounts.getOrDefault("ASSIGNED", 0L);
        long inProgress = orderCounts.getOrDefault("IN_PROGRESS", 0L);
        long done = orderCounts.getOrDefault("DONE", 0L);
        long students = userCounts.getOrDefault("STUDENT", 0L);
        long workers = userCounts.getOrDefault("WORKER", 0L);
        long admins = userCounts.getOrDefault("ADMIN", 0L);

        return new AdminOverview(open + assigned + inProgress + done, open, assigned, inProgress, done,
            students + workers + admins, students, workers, admins,
            totalReviews, Math.round(avg * 10) / 10.0);
    }

    public List<WorkOrder> orders(AuthService.Actor actor, WorkOrder.Status status, WorkOrder.Category category) {
        auth.require(actor, AuthService.Role.ADMIN);
        QueryWrapper<WorkOrder> q = new QueryWrapper<WorkOrder>().orderByDesc("id");
        if (status != null) q.eq("status", status.name());
        if (category != null) q.eq("category", category.name());
        return orderMapper.selectList(q);
    }

    public List<AdminUserView> users(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.ADMIN);
        return userMapper.selectList(new QueryWrapper<AppUser>().orderByAsc("id")).stream()
            .map(u -> new AdminUserView(u.id, u.username, u.role, u.displayName,
                Boolean.TRUE.equals(u.enabled), u.createdAt))
            .toList();
    }

    public AdminUserView setUserStatus(AuthService.Actor actor, long userId, boolean enabled) {
        return auth.setEnabled(actor, userId, enabled);
    }

    // 把 [{status=OPEN, cnt=3}, ...] 这样的分组结果转成 Map<分组值, 数量>，列名大小写不敏感。
    private static Map<String, Long> toCountMap(List<Map<String, Object>> rows, String keyColumn) {
        Map<String, Long> result = new HashMap<>();
        if (rows == null) return result;
        for (Map<String, Object> row : rows) {
            Object key = valueIgnoreCase(row, keyColumn);
            if (key != null) {
                result.put(key.toString(), number(row, "cnt").longValue());
            }
        }
        return result;
    }

    private static Number number(Map<String, Object> row, String column) {
        Object value = valueIgnoreCase(row, column);
        return value instanceof Number n ? n : 0L;
    }

    private static Object valueIgnoreCase(Map<String, Object> row, String column) {
        if (row == null) return null;
        if (row.containsKey(column)) return row.get(column);
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(column)) {
                return entry.getValue();
            }
        }
        return null;
    }
}