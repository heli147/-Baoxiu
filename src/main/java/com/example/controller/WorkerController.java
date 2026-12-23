package com.example.controller;

import com.example.dto.WorkerRating;
import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@Tag(name = "维修员作业", description = "维修员评分榜与评分统计")
@RestController
@RequestMapping("/api/workers")
@SecurityRequirement(name = "token")
public class WorkerController {
    private final OrderService service;

    public WorkerController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "维修员评分榜（按平均分降序，可按擅长类别筛选）")
    List<WorkerRating> board(@Parameter(hidden = true) AuthService.Actor actor,
                             @RequestParam(required = false) WorkOrder.Category category) {
        return service.workerBoard(category == null ? null : category.name());
    }

    @GetMapping("/{id}/rating")
    @Operation(summary = "单个维修员评分统计（平均分与评价数）")
    WorkerRating rating(@Parameter(hidden = true) AuthService.Actor actor, @PathVariable("id") long id) {
        return service.workerRating(id);
    }
}