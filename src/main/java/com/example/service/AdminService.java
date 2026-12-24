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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * 管理员后台服务：平台概览、全部工单（可按状态 / 类别 / 关键字筛选）、
 * 账号列表与启用 / 禁用、数据看板统计。
 */
@Service
public class AdminService {
    /** 账号与权限服务：负责管理员身份校验与账号管理。 */
    private final AuthService auth;
    /** 工单表访问入口。 */
    private final OrderMapper orderMapper;
    /** 工单评价表访问入口。 */
    private final OrderReviewMapper reviewMapper;
    /** 账号表访问入口。 */
    private final AppUserMapper userMapper;
    /** 工单业务服务：复用创建者 / 维修员展示名回填等逻辑。 */
    private final OrderService orderService;

    /** 构造并注入统计所需的各个 Mapper 与业务服务。 */
    public AdminService(AuthService auth, OrderMapper orderMapper,
                        OrderReviewMapper reviewMapper, AppUserMapper userMapper,
                        OrderService orderService) {
        this.auth = auth;
        this.orderMapper = orderMapper;
        this.reviewMapper = reviewMapper;
        this.userMapper = userMapper;
        this.orderService = orderService;
    }

    /** 管理员身份校验后返回平台概览统计。 */
    public AdminOverview overview(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.ADMIN);
        return buildOverview();
    }

    /**
     * 汇总平台概览数据：工单各状态数量、各角色人数、评价总数与平均分。
     * 全部使用数据库聚合（GROUP BY / COUNT / AVG），不再把整表数据加载进内存。
     */
    private AdminOverview buildOverview() {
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
        long cancelled = orderCounts.getOrDefault("CANCELLED", 0L);
        long totalOrders = orderCounts.values().stream().mapToLong(Long::longValue).sum();
        long students = userCounts.getOrDefault("STUDENT", 0L);
        long workers = userCounts.getOrDefault("WORKER", 0L);
        long admins = userCounts.getOrDefault("ADMIN", 0L);

        // 评价平均分保留一位小数后随概览一并返回。
        return new AdminOverview(totalOrders, open, assigned, inProgress, done, cancelled,
            students + workers + admins, students, workers, admins,
            totalReviews, Math.round(avg * 10) / 10.0);
    }

    /**
     * 查询全部工单：支持按状态、类别过滤；关键字（单号、宿舍、描述、学生或维修员姓名）在内存中做包含匹配；
     * 结果附带学生 / 维修员展示名。
     */
    public List<WorkOrder> orders(AuthService.Actor actor, String status, String category, String keyword) {
        auth.require(actor, AuthService.Role.ADMIN);
        QueryWrapper<WorkOrder> q = new QueryWrapper<WorkOrder>().orderByDesc("id");
        if (status != null && !status.isBlank()) q.eq("status", status);
        if (category != null && !category.isBlank()) q.eq("category", category);
        List<WorkOrder> list = orderMapper.selectList(q);
        // 先把需要展示的姓名与评价状态回填，再按关键字过滤。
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

    /** 管理员查看账号列表（委托 AuthService）。 */
    public List<AdminUserView> users(AuthService.Actor actor) {
        return auth.listUsers(actor);
    }

    /** 管理员启用 / 禁用指定账号（委托 AuthService）。 */
    public AdminUserView setUserStatus(AuthService.Actor actor, long userId, boolean enabled) {
        return auth.setEnabled(actor, userId, enabled);
    }

    /**
     * 数据看板：概览 + 近 7 天新增趋势 + 类别分布 + 维修员完成排行 + 平均处理时长（小时）。
     */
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

    /**
     * 把 [{status=OPEN, cnt=3}, ...] 这样的分组结果转成 Map<分组值, 数量>，列名大小写不敏感。
     */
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

    /** 从分组结果行中取出数值列；缺失或不是数字时按 0 处理。 */
    private static Number number(Map<String, Object> row, String column) {
        Object value = valueIgnoreCase(row, column);
        return value instanceof Number n ? n : 0L;
    }

    /** 按列名大小写不敏感地取值（兼容不同数据库返回的列名大小写）。 */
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
