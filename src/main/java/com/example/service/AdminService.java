package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.dto.AdminDashboard;
import com.example.dto.AdminOverview;
import com.example.dto.AdminUserView;
import com.example.entity.AppUser;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.mapper.AppUserMapper;
import com.example.mapper.OrderMapper;
import com.example.mapper.OrderReviewMapper;
import com.example.security.AuthService;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

// 管理员后台：平台概览、全部工单（可按状态/类别/关键字筛选）、账号列表与启用/禁用、数据看板。
@Service
public class AdminService {
    private final AuthService auth;
    private final OrderMapper orderMapper;
    private final OrderReviewMapper reviewMapper;
    private final AppUserMapper userMapper;
    private final OrderService orderService;

    public AdminService(AuthService auth, OrderMapper orderMapper,
                        OrderReviewMapper reviewMapper, AppUserMapper userMapper,
                        OrderService orderService) {
        this.auth = auth;
        this.orderMapper = orderMapper;
        this.reviewMapper = reviewMapper;
        this.userMapper = userMapper;
        this.orderService = orderService;
    }

    public AdminOverview overview(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.ADMIN);
        return buildOverview();
    }

    private AdminOverview buildOverview() {
        List<OrderReview> reviews = reviewMapper.selectList(null);
        double avg = reviews.stream().mapToInt(r -> r.rating).average().orElse(0.0);
        return new AdminOverview(
            orderMapper.selectCount(null),
            countOrders("OPEN"), countOrders("ASSIGNED"), countOrders("IN_PROGRESS"), countOrders("DONE"),
            countOrders("CANCELLED"),
            userMapper.selectCount(null),
            countUsers("STUDENT"), countUsers("WORKER"), countUsers("ADMIN"),
            reviews.size(), Math.round(avg * 10) / 10.0);
    }

    // 全部工单：状态 / 类别 / 关键字（单号、宿舍、描述、学生或维修员姓名）过滤，附带展示名。
    public List<WorkOrder> orders(AuthService.Actor actor, String status, String category, String keyword) {
        auth.require(actor, AuthService.Role.ADMIN);
        QueryWrapper<WorkOrder> q = new QueryWrapper<WorkOrder>().orderByDesc("id");
        if (status != null && !status.isBlank()) q.eq("status", status);
        if (category != null && !category.isBlank()) q.eq("category", category);
        List<WorkOrder> list = orderMapper.selectList(q);
        orderService.decorateOrders(list);
        if (keyword == null || keyword.isBlank()) {
            return list;
        }
        String kw = keyword.strip().toLowerCase(Locale.ROOT);
        List<WorkOrder> filtered = new ArrayList<>();
        for (WorkOrder o : list) {
            String haystack = ("#" + o.id + " " + o.room + " " + o.description + " "
                + o.studentName + " " + (o.workerName == null ? "" : o.workerName)).toLowerCase(Locale.ROOT);
            if (haystack.contains(kw)) filtered.add(o);
        }
        return filtered;
    }

    public List<AdminUserView> users(AuthService.Actor actor) {
        return auth.listUsers(actor);
    }

    public AdminUserView setUserStatus(AuthService.Actor actor, long userId, boolean enabled) {
        return auth.setEnabled(actor, userId, enabled);
    }

    // 数据看板：概览 + 近 7 天新增趋势 + 类别分布 + 维修员完成排行 + 平均处理时长（小时）。
    public AdminDashboard dashboard(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.ADMIN);
        List<WorkOrder> all = orderMapper.selectList(null);
        AdminOverview overview = buildOverview();

        // 近 7 天新增（含今天，按日期升序）
        LocalDate today = LocalDate.now();
        Map<LocalDate, Long> perDay = new HashMap<>();
        for (WorkOrder o : all) {
            if (o.createdAt != null) {
                perDay.merge(o.createdAt.toLocalDate(), 1L, Long::sum);
            }
        }
        DateTimeFormatter keyFmt = DateTimeFormatter.ofPattern("MM-dd");
        List<AdminDashboard.DayStat> daily = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            daily.add(new AdminDashboard.DayStat(d.toString(), d.format(keyFmt), perDay.getOrDefault(d, 0L)));
        }

        // 类别分布（固定四类顺序）
        Map<WorkOrder.Category, Long> catCount = new EnumMap<>(WorkOrder.Category.class);
        for (WorkOrder o : all) {
            if (o.category != null) catCount.merge(o.category, 1L, Long::sum);
        }
        List<AdminDashboard.CategoryStat> categories = new ArrayList<>();
        for (WorkOrder.Category c : WorkOrder.Category.values()) {
            categories.add(new AdminDashboard.CategoryStat(c.name(), catCount.getOrDefault(c, 0L)));
        }

        // 维修员排行：完成工单数 + 收到评价的平均分 / 评价数
        Map<Long, Long> orderWorker = new HashMap<>();
        for (WorkOrder o : all) {
            if (o.workerId != null) orderWorker.put(o.id, o.workerId);
        }
        Map<Long, long[]> accumulator = new HashMap<>(); // [reviewCount, ratingSum]
        for (OrderReview r : reviewMapper.selectList(null)) {
            Long wid = orderWorker.get(r.orderId);
            if (wid == null) continue;
            long[] acc = accumulator.computeIfAbsent(wid, k -> new long[2]);
            acc[0]++;
            acc[1] += r.rating;
        }
        List<AdminDashboard.WorkerStat> ranks = new ArrayList<>();
        for (AppUser u : userMapper.selectList(new QueryWrapper<AppUser>().eq("role", "WORKER"))) {
            long done = all.stream().filter(o -> o.workerId != null && o.workerId.equals(u.id)
                && o.status == WorkOrder.Status.DONE).count();
            long[] acc = accumulator.getOrDefault(u.id, new long[2]);
            double avg = acc[0] == 0 ? 0.0 : Math.round(acc[1] * 10.0 / acc[0]) / 10.0;
            ranks.add(new AdminDashboard.WorkerStat(u.id, u.displayName, done, avg, acc[0]));
        }
        ranks.sort((a, b) -> {
            int cmp = Double.compare(b.averageRating(), a.averageRating());
            return cmp != 0 ? cmp : Long.compare(b.doneCount(), a.doneCount());
        });

        // 平均处理时长：DONE 工单从提交到完工的小时差
        long minutes = 0;
        long doneCount = 0;
        for (WorkOrder o : all) {
            if (o.status == WorkOrder.Status.DONE && o.createdAt != null && o.updatedAt != null) {
                minutes += Math.max(0, Duration.between(o.createdAt, o.updatedAt).toMinutes());
                doneCount++;
            }
        }
        double avgHandleHours = doneCount == 0 ? 0.0 : Math.round(minutes / 60.0 / doneCount * 10.0) / 10.0;

        return new AdminDashboard(overview, daily, categories, ranks, avgHandleHours);
    }

    private long countOrders(String status) {
        return orderMapper.selectCount(new QueryWrapper<WorkOrder>().eq("status", status));
    }

    private long countUsers(String role) {
        return userMapper.selectCount(new QueryWrapper<AppUser>().eq("role", role));
    }
}