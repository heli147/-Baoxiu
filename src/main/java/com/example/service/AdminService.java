package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.dto.AdminOverview;
import com.example.dto.AdminUserView;
import com.example.entity.AppUser;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.mapper.AppUserMapper;
import com.example.mapper.OrderMapper;
import com.example.mapper.OrderReviewMapper;
import com.example.security.AuthService;
import java.util.List;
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

    public AdminOverview overview(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.ADMIN);
        List<OrderReview> reviews = reviewMapper.selectList(null);
        double avg = reviews.stream().mapToInt(r -> r.rating).average().orElse(0.0);
        return new AdminOverview(
            orderMapper.selectCount(null),
            countOrders("OPEN"), countOrders("ASSIGNED"), countOrders("IN_PROGRESS"), countOrders("DONE"),
            userMapper.selectCount(null),
            countUsers("STUDENT"), countUsers("WORKER"), countUsers("ADMIN"),
            reviews.size(), Math.round(avg * 10) / 10.0);
    }

    public List<WorkOrder> orders(AuthService.Actor actor, String status, String category) {
        auth.require(actor, AuthService.Role.ADMIN);
        QueryWrapper<WorkOrder> q = new QueryWrapper<WorkOrder>().orderByDesc("id");
        if (status != null && !status.isBlank()) q.eq("status", status);
        if (category != null && !category.isBlank()) q.eq("category", category);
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

    private long countOrders(String status) {
        return orderMapper.selectCount(new QueryWrapper<WorkOrder>().eq("status", status));
    }

    private long countUsers(String role) {
        return userMapper.selectCount(new QueryWrapper<AppUser>().eq("role", role));
    }
}