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
@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "token")
public class OrderController {
    private final OrderService service;
    private final AuthService auth;

    public OrderController(OrderService service, AuthService auth) {
        this.service = service;
        this.auth = auth;
    }

    @Tag(name = "学生报修")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "学生提交报修并生成工单")
    WorkOrder create(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @Valid @RequestBody CreateOrderRequest input) {
        return service.create(auth.resolve(token), input);
    }

    @Tag(name = "学生报修")
    @GetMapping("/mine")
    @Operation(summary = "学生查看本人报修")
    List<WorkOrder> mine(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        return service.mine(auth.resolve(token));
    }

    @Tag(name = "维修员作业")
    @GetMapping("/available")
    @Operation(summary = "维修员查看待接工单")
    List<WorkOrder> available(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        return service.available(auth.resolve(token));
    }

    @Tag(name = "维修员作业")
    @GetMapping("/tasks")
    @Operation(summary = "维修员查看本人任务")
    List<WorkOrder> tasks(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token) {
        return service.tasks(auth.resolve(token));
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/claim")
    @Operation(summary = "维修员抢单")
    WorkOrder claim(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                    @PathVariable("id") long id) {
        return service.claim(auth.resolve(token), id);
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/start")
    @Operation(summary = "当前负责人开工")
    WorkOrder start(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                    @PathVariable("id") long id,
                    @Valid @RequestBody ProgressRequest input) {
        return service.start(auth.resolve(token), id, input.note().strip());
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/finish")
    @Operation(summary = "当前负责人完工")
    WorkOrder finish(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @PathVariable("id") long id,
                     @Valid @RequestBody ProgressRequest input) {
        return service.finish(auth.resolve(token), id, input.note().strip());
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/history")
    @Operation(summary = "查看工单历史（报修学生或当前负责人）")
    List<OrderEvent> history(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                             @PathVariable("id") long id) {
        return service.history(auth.resolve(token), id);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}")
    @Operation(summary = "查看工单详情（报修学生或当前负责人）")
    WorkOrder detail(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @PathVariable("id") long id) {
        return service.detail(auth.resolve(token), id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "报修学生评价已完成的工单")
    OrderReview review(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                       @PathVariable("id") long id,
                       @Valid @RequestBody CreateReviewRequest input) {
        return service.review(auth.resolve(token), id, input);
    }

    @Tag(name = "学生报修")
    @GetMapping("/{id}/review")
    @Operation(summary = "查看工单评价（报修学生或当前负责人）")
    OrderReview reviewOf(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                         @PathVariable("id") long id) {
        return service.reviewOf(auth.resolve(token), id);
    }

}