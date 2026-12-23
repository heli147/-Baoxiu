package com.example.controller;

import com.example.dto.CreateOrderRequest;
import com.example.dto.CreateReviewRequest;
import com.example.dto.ProgressRequest;
import com.example.entity.OrderEvent;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// 接口层：调用链入口 Controller → OrderService → OrderMapper → MySQL。
// 身份认证兼容两种方式（由 ActorArgumentResolver 统一解析并注入 actor 参数）：
//   1. 登录令牌：请求头 Authorization: Bearer <token>（/api/auth/login 获取）
//   2. 课堂凭据：请求头 X-Demo-Key: student-101 等（保留实验一/实验二验收脚本兼容，可通过配置关闭）
@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "token")
@SecurityRequirement(name = "classroom")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @Tag(name = "学生报修")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "学生提交报修并生成工单")
    WorkOrder create(@Parameter(hidden = true) AuthService.Actor actor,
                     @Valid @RequestBody CreateOrderRequest input) {
        return service.create(actor, input);
    }

    @Tag(name = "学生报修")
    @GetMapping("/mine")
    @Operation(summary = "学生查看本人报修")
    List<WorkOrder> mine(@Parameter(hidden = true) AuthService.Actor actor) {
        return service.mine(actor);
    }

    @Tag(name = "维修员作业")
    @GetMapping("/available")
    @Operation(summary = "维修员查看待接工单")
    List<WorkOrder> available(@Parameter(hidden = true) AuthService.Actor actor) {
        return service.available(actor);
    }

    @Tag(name = "维修员作业")
    @GetMapping("/tasks")
    @Operation(summary = "维修员查看本人任务")
    List<WorkOrder> tasks(@Parameter(hidden = true) AuthService.Actor actor) {
        return service.tasks(actor);
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/claim")
    @Operation(summary = "维修员抢单")
    WorkOrder claim(@Parameter(hidden = true) AuthService.Actor actor, @PathVariable("id") long id) {
        return service.claim(actor, id);
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/start")
    @Operation(summary = "当前负责人开工")
    WorkOrder start(@Parameter(hidden = true) AuthService.Actor actor,
                    @PathVariable("id") long id,
                    @Valid @RequestBody ProgressRequest input) {
        return service.start(actor, id, input.note().strip());
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/finish")
    @Operation(summary = "当前负责人完工")
    WorkOrder finish(@Parameter(hidden = true) AuthService.Actor actor,
                     @PathVariable("id") long id,
                     @Valid @RequestBody ProgressRequest input) {
        return service.finish(actor, id, input.note().strip());
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/history")
    @Operation(summary = "查看工单历史（报修学生或当前负责人）")
    List<OrderEvent> history(@Parameter(hidden = true) AuthService.Actor actor, @PathVariable("id") long id) {
        return service.history(actor, id);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}")
    @Operation(summary = "查看工单详情（报修学生或当前负责人）")
    WorkOrder detail(@Parameter(hidden = true) AuthService.Actor actor, @PathVariable("id") long id) {
        return service.detail(actor, id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "报修学生评价已完成的工单")
    OrderReview review(@Parameter(hidden = true) AuthService.Actor actor,
                       @PathVariable("id") long id,
                       @Valid @RequestBody CreateReviewRequest input) {
        return service.review(actor, id, input);
    }

    @Tag(name = "学生报修")
    @GetMapping("/{id}/review")
    @Operation(summary = "查看工单评价（报修学生或当前负责人）")
    OrderReview reviewOf(@Parameter(hidden = true) AuthService.Actor actor, @PathVariable("id") long id) {
        return service.reviewOf(actor, id);
    }

}