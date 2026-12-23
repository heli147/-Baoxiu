package com.example.controller;

import com.example.dto.AdminDashboard;
import com.example.dto.AdminOverview;
import com.example.dto.AdminUserView;
import com.example.dto.ReassignRequest;
import com.example.dto.UserStatusRequest;
import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.AdminService;
import com.example.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@Tag(name = "管理员", description = "平台概览、工单管理、账号管理（仅 ADMIN 角色）")
@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "token")
public class AdminController {
    private final AdminService admin;
    private final OrderService orders;

    public AdminController(AdminService admin, OrderService orders) {
        this.admin = admin;
        this.orders = orders;
    }

    @GetMapping("/overview")
    @Operation(summary = "平台数据概览（工单各状态数量、账号、评价）")
    AdminOverview overview(@Parameter(hidden = true) AuthService.Actor actor) {
        return admin.overview(actor);
    }

    @GetMapping("/dashboard")
    @Operation(summary = "数据看板：概览、近 7 天新增趋势、类别分布、维修员排行、平均处理时长")
    AdminDashboard dashboard(@Parameter(hidden = true) AuthService.Actor actor) {
        return admin.dashboard(actor);
    }

    @GetMapping("/orders")
    @Operation(summary = "全部工单（可按 status / category / keyword 筛选）")
    List<WorkOrder> orders(@Parameter(hidden = true) AuthService.Actor actor,
                           @RequestParam(required = false) WorkOrder.Status status,
                           @RequestParam(required = false) WorkOrder.Category category,
                           @RequestParam(required = false) String keyword) {
        return admin.orders(actor, status == null ? null : status.name(),
            category == null ? null : category.name(), keyword);
    }

    @GetMapping("/users")
    @Operation(summary = "全部账号列表")
    List<AdminUserView> users(@Parameter(hidden = true) AuthService.Actor actor) {
        return admin.users(actor);
    }

    @PostMapping("/users/{id}/status")
    @Operation(summary = "启用/禁用账号（不能禁用自己）")
    AdminUserView setStatus(@Parameter(hidden = true) AuthService.Actor actor,
                            @PathVariable("id") long id,
                            @Valid @RequestBody UserStatusRequest input) {
        return admin.setUserStatus(actor, id, input.enabled());
    }

    @PostMapping("/orders/{id}/reassign")
    @Operation(summary = "改派工单负责人（仅已接单/维修中）")
    WorkOrder reassign(@Parameter(hidden = true) AuthService.Actor actor,
                       @PathVariable("id") long id,
                       @Valid @RequestBody ReassignRequest input) {
        return orders.reassign(actor, id, input.workerId());
    }
}