package com.example.controller;

import com.example.dto.CreateCommentRequest;
import com.example.dto.CreateOrderRequest;
import com.example.dto.CreateReviewRequest;
import com.example.dto.OrderCommentView;
import com.example.dto.ProgressRequest;
import com.example.dto.ReopenRequest;
import com.example.entity.OrderEvent;
import com.example.entity.OrderImage;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.ImageService;
import com.example.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

// 接口层：调用链入口 Controller → OrderService → OrderMapper → MySQL。
@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "token")
public class OrderController {
    private final OrderService service;
    private final AuthService auth;
    private final ImageService images;

    public OrderController(OrderService service, AuthService auth, ImageService images) {
        this.service = service;
        this.auth = auth;
        this.images = images;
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

    @Tag(name = "学生报修")
    @PostMapping("/{id}/images")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "上传工单现场照片（报修学生或负责维修员，image/*，≤5MB）")
    OrderImage uploadImage(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                           @PathVariable("id") long id,
                           @RequestParam("file") MultipartFile file) {
        return images.upload(auth.resolve(token), id, file);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/images")
    @Operation(summary = "查看工单照片列表（报修学生或当前负责人）")
    List<OrderImage> imagesOf(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                              @PathVariable("id") long id) {
        return images.list(auth.resolve(token), id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/cancel")
    @Operation(summary = "学生取消本人未被接单的工单")
    WorkOrder cancel(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @PathVariable("id") long id) {
        return service.cancel(auth.resolve(token), id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/remind")
    @Operation(summary = "学生催单：提醒当前负责人尽快处理")
    WorkOrder remind(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @PathVariable("id") long id) {
        return service.remind(auth.resolve(token), id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/reopen")
    @Operation(summary = "学生申请返修（已完成且未评价的工单，状态回到维修中）")
    WorkOrder reopen(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                     @PathVariable("id") long id,
                     @Valid @RequestBody(required = false) ReopenRequest input) {
        return service.reopen(auth.resolve(token), id, input == null ? null : input.note());
    }

    @Tag(name = "工单通用")
    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "工单留言（报修学生 / 当前负责人 / 管理员）")
    OrderCommentView addComment(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                                @PathVariable("id") long id,
                                @Valid @RequestBody CreateCommentRequest input) {
        return service.addComment(auth.resolve(token), id, input);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/comments")
    @Operation(summary = "查看工单留言列表（报修学生 / 当前负责人 / 管理员）")
    List<OrderCommentView> comments(@Parameter(hidden = true) @RequestHeader(name = "Authorization", required = false) String token,
                                    @PathVariable("id") long id) {
        return service.comments(auth.resolve(token), id);
    }

}