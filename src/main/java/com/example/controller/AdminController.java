package com.example.controller;

import com.example.dto.AdminOverview;
import com.example.dto.AdminUserView;
import com.example.dto.UserStatusRequest;
import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.AdminService;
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

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/overview")
    @Operation(summary = "平台数据概览（工单各状态数量、账号、评价）")
    AdminOverview overview(@Parameter(hidden = true) AuthService.Actor actor) {
        return admin.overview(actor);
    }

    @GetMapping("/orders")
    @Operation(summary = "全部工单（可按 status / category 筛选）")
    List<WorkOrder> orders(@Parameter(hidden = true) AuthService.Actor actor,
                           @RequestParam(required = false) WorkOrder.Status status,
                           @RequestParam(required = false) WorkOrder.Category category) {
        return admin.orders(actor, status, category);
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

}