package com.example.controller;

import com.example.security.DemoIdentity;
import com.example.dto.CreateOrderRequest;
import com.example.dto.ProgressRequest;
import com.example.entity.OrderEvent;
import com.example.entity.WorkOrder;
import com.example.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// 调用关系：Swagger/HTTP → OrderController（报修/查询/抢单/开工/完工/历史）→ OrderService
@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "classroom")
public class OrderController {
    private final OrderService service;
    private final DemoIdentity identity;

    public OrderController(OrderService service, DemoIdentity identity) {
        this.service = service;
        this.identity = identity;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "学生提交报修并生成工单")
    WorkOrder create(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                     @Valid @RequestBody CreateOrderRequest input) {
        return service.create(identity.resolve(key), input);
    }

    @GetMapping("/mine")
    @Operation(summary = "学生查看本人报修")
    List<WorkOrder> mine(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key) {
        return service.mine(identity.resolve(key));
    }

    @GetMapping("/available")
    @Operation(summary = "维修员查看待接单工单")
    List<WorkOrder> available(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key) {
        return service.available(identity.resolve(key));
    }

    @GetMapping("/tasks")
    @Operation(summary = "维修员查看本人任务")
    List<WorkOrder> tasks(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key) {
        return service.tasks(identity.resolve(key));
    }

    @PostMapping("/{id}/claim")
    @Operation(summary = "维修员领取待接单工单")
    WorkOrder claim(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                    @PathVariable long id) {
        return service.claim(identity.resolve(key), id);
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "负责人开始维修")
    WorkOrder start(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                    @PathVariable long id,
                    @Valid @RequestBody ProgressRequest input) {
        return service.progress(identity.resolve(key), id, WorkOrder.Status.IN_PROGRESS, input.note());
    }

    @PostMapping("/{id}/finish")
    @Operation(summary = "负责人完成维修")
    WorkOrder finish(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                     @PathVariable long id,
                     @Valid @RequestBody ProgressRequest input) {
        return service.progress(identity.resolve(key), id, WorkOrder.Status.DONE, input.note());
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "报修学生本人或当前负责人查看工单历史")
    List<OrderEvent> history(@Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                             @PathVariable long id) {
        return service.history(identity.resolve(key), id);
    }

}