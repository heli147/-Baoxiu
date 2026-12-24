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

/**
 * 工单接口层：报修提交、抢单、开工、完工、评价、照片、留言等。
 *
 * <p>调用链：Controller → OrderService → OrderMapper → MySQL。
 * 当前登录用户由 ActorArgumentResolver 解析为 {@code AuthService.Actor} 参数，
 * 具体的权限校验与状态流转规则都放在 Service 层。</p>
 */
@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "token")
public class OrderController {
    private final OrderService service;
    private final ImageService images;

    /** 通过构造器注入工单服务与图片服务，便于测试时替换实现 */
    public OrderController(OrderService service, ImageService images) {
        this.service = service;
        this.images = images;
    }

    // ===== 学生报修 =====

    @Tag(name = "学生报修")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "学生提交报修并生成工单")
    WorkOrder create(@Parameter(hidden = true) AuthService.Actor actor,
                     @Valid @RequestBody CreateOrderRequest input) {
        // 校验与初始状态在 Service 中完成，成功时返回 201 和新建工单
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
    WorkOrder claim(@Parameter(hidden = true) AuthService.Actor actor,
                    @PathVariable("id") long id) {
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
    List<OrderEvent> history(@Parameter(hidden = true) AuthService.Actor actor,
                             @PathVariable("id") long id) {
        return service.history(actor, id);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}")
    @Operation(summary = "查看工单详情（报修学生或当前负责人）")
    WorkOrder detail(@Parameter(hidden = true) AuthService.Actor actor,
                     @PathVariable("id") long id) {
        // 仅报修学生本人或当前负责维修员可查看
        return service.detail(actor, id);
    }

    // ===== 评价 =====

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
    OrderReview reviewOf(@Parameter(hidden = true) AuthService.Actor actor,
                         @PathVariable("id") long id) {
        return service.reviewOf(actor, id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/images")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "上传工单现场照片（报修学生或负责维修员，image/*，≤5MB）")
    OrderImage uploadImage(@Parameter(hidden = true) AuthService.Actor actor,
                           @PathVariable("id") long id,
                           @RequestParam("file") MultipartFile file) {
        return images.upload(actor, id, file);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/images")
    @Operation(summary = "查看工单照片列表（报修学生或当前负责人）")
    List<OrderImage> imagesOf(@Parameter(hidden = true) AuthService.Actor actor,
                              @PathVariable("id") long id) {
        return images.list(actor, id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/cancel")
    @Operation(summary = "学生取消本人未被接单的工单")
    WorkOrder cancel(@Parameter(hidden = true) AuthService.Actor actor,
                     @PathVariable("id") long id) {
        // 仅 PENDING（未被接单）的工单允许取消
        return service.cancel(actor, id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/remind")
    @Operation(summary = "学生催单：提醒当前负责人尽快处理")
    WorkOrder remind(@Parameter(hidden = true) AuthService.Actor actor,
                     @PathVariable("id") long id) {
        // 催单会给当前负责维修员发送站内通知
        return service.remind(actor, id);
    }

    @Tag(name = "学生报修")
    @PostMapping("/{id}/reopen")
    @Operation(summary = "学生申请返修（已完成且未评价的工单，状态回到维修中）")
    WorkOrder reopen(@Parameter(hidden = true) AuthService.Actor actor,
                     @PathVariable("id") long id,
                     @Valid @RequestBody(required = false) ReopenRequest input) {
        // 返修申请体可以为空，此时仅改变状态不带说明
        return service.reopen(actor, id, input == null ? null : input.note());
    }

    // ===== 留言 =====

    @Tag(name = "工单通用")
    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "工单留言（报修学生 / 当前负责人 / 管理员）")
    OrderCommentView addComment(@Parameter(hidden = true) AuthService.Actor actor,
                                @PathVariable("id") long id,
                                @Valid @RequestBody CreateCommentRequest input) {
        return service.addComment(actor, id, input);
    }

    @Tag(name = "工单通用")
    @GetMapping("/{id}/comments")
    @Operation(summary = "查看工单留言列表（报修学生 / 当前负责人 / 管理员）")
    List<OrderCommentView> comments(@Parameter(hidden = true) AuthService.Actor actor,
                                    @PathVariable("id") long id) {
        return service.comments(actor, id);
    }
}
