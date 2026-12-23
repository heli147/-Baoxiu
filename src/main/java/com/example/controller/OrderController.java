package com.example.controller;

import com.example.dto.CreateOrderRequest;
import com.example.dto.CreateReviewRequest;
import com.example.dto.ProgressRequest;
import com.example.entity.OrderEvent;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.security.DemoIdentity;
import com.example.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

// 接口层：调用链入口 Controller → OrderService → OrderMapper → MySQL。
// 身份认证兼容两种方式：
//   1. 队友版本的登录令牌：请求头 Authorization: Bearer <token>（/api/auth/login 获取）
//   2. 实验一/实验二的课堂凭据：请求头 X-Demo-Key: student-101 等（保留实验二验收脚本兼容）
@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "token")
@SecurityRequirement(name = "classroom")
public class OrderController {
    private final OrderService service;
    private final AuthService auth;
    private final DemoIdentity classroom;

    public OrderController(OrderService service, AuthService auth, DemoIdentity classroom) {
        this.service = service;
        this.auth = auth;
        this.classroom = classroom;
    }

    // 优先解析登录令牌；未携带令牌时回退到课堂凭据。
    private AuthService.Actor actor(String token, String demoKey) {
        if (token != null && !token.isBlank()) {
            return auth.resolve(token);
        }
        if (demoKey != null && !demoKey.isBlank()) {
            DemoIdentity.Actor a = classroom.resolve(demoKey);
            return new AuthService.Actor(a.id(), AuthService.Role.valueOf(a.role().name()), a.name());
        }
        throw new ResponseStatusException(UNAUTHORIZED, "请先登录");
    }

    @Tag(name = "学生报修")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "学生提交报修并生成工单")
    WorkOrder create(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                     @Valid @RequestBody CreateOrderRequest input) {
        return service.create(actor(token, key), input);
    }

    @Tag(name = "学生报修")
    @GetMapping("/mine")
    @Operation(summary = "学生查看本人报修")
    List<WorkOrder> mine(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                         @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key) {
        return service.mine(actor(token, key));
    }

    @Tag(name = "维修员作业")
    @GetMapping("/available")
    @Operation(summary = "维修员查看待接工单")
    List<WorkOrder> available(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                              @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key) {
        return service.available(actor(token, key));
    }

    @Tag(name = "维修员作业")
    @GetMapping("/tasks")
    @Operation(summary = "维修员查看本人任务")
    List<WorkOrder> tasks(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                          @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key) {
        return service.tasks(actor(token, key));
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/claim")
    @Operation(summary = "维修员抢单")
    WorkOrder claim(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                    @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                    @PathVariable("id") long id) {
        return service.claim(actor(token, key), id);
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/start")
    @Operation(summary = "当前负责人开工")
    WorkOrder start(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                    @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                    @PathVariable("id") long id,
                    @Valid @RequestBody ProgressRequest input) {
        return service.start(actor(token, key), id, input.note().strip());
    }

    @Tag(name = "维修员作业")
    @PostMapping("/{id}/finish")
    @Operation(summary = "当前负责人完工")
    WorkOrder finish(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                     @PathVariable("id") long id,
                     @Valid @RequestBody ProgressRequest input) {
        return service.finish(actor(token, key), id, input.note().strip());
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/history")
    @Operation(summary = "查看工单历史（报修学生或当前负责人）")
    List<OrderEvent> history(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                             @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                             @PathVariable("id") long id) {
        return service.history(actor(token, key), id);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}")
    @Operation(summary = "查看工单详情（报修学生或当前负责人）")
    WorkOrder detail(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                     @PathVariable("id") long id) {
        return service.detail(actor(token, key), id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "报修学生评价已完成的工单")
    OrderReview review(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                       @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                       @PathVariable("id") long id,
                       @Valid @RequestBody CreateReviewRequest input) {
        return service.review(actor(token, key), id, input);
    }

    @Tag(name = "学生报修")
    @GetMapping("/{id}/review")
    @Operation(summary = "查看工单评价（报修学生或当前负责人）")
    OrderReview reviewOf(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                         @Parameter(hidden = true) @RequestHeader(name = "X-Demo-Key", required = false) String key,
                         @PathVariable("id") long id) {
        return service.reviewOf(actor(token, key), id);
    }

}