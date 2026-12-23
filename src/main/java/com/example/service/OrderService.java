package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.security.AuthService;
import com.example.dto.CreateOrderRequest;
import com.example.dto.CreateReviewRequest;
import com.example.dto.WorkerRating;
import com.example.entity.OrderEvent;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.mapper.OrderEventMapper;
import com.example.mapper.OrderMapper;
import com.example.mapper.OrderReviewMapper;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static com.example.entity.WorkOrder.Status.*;
import static com.example.security.AuthService.Role.*;
import static org.springframework.http.HttpStatus.*;

// 业务层：上接 OrderController，下接 OrderMapper；学生编号只来自身份对象，不接受客户端传入。
@Service
public class OrderService {
    private static final Logger LOG = LoggerFactory.getLogger(OrderService.class);

    private final OrderMapper mapper;
    private final OrderEventMapper eventMapper;
    private final OrderReviewMapper reviewMapper;
    private final AuthService identity;

    public OrderService(OrderMapper mapper, OrderEventMapper eventMapper,
                        OrderReviewMapper reviewMapper, AuthService identity) {
        this.mapper = mapper;
        this.eventMapper = eventMapper;
        this.reviewMapper = reviewMapper;
        this.identity = identity;
    }

    @Transactional
    public WorkOrder create(AuthService.Actor actor, CreateOrderRequest input) {
        identity.require(actor, STUDENT);
        WorkOrder order = new WorkOrder();
        order.studentId = actor.id();
        order.category = input.category();
        order.room = input.room().strip();
        order.description = input.description().strip();
        mapper.insert(order);
        log(order.id, actor.id(), "CREATE", WorkOrder.Status.OPEN, "提交报修");
        LOG.info("学生 {} 提交报修，工单 {}", actor.id(), order.id);
        return find(order.id);
    }

    public List<WorkOrder> mine(AuthService.Actor actor) {
        identity.require(actor, STUDENT);
        return mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("student_id", actor.id())
            .orderByDesc("id"));
    }

    // 待接池：只查 OPEN，先到先抢按 id 升序。
    public List<WorkOrder> available(AuthService.Actor actor) {
        identity.require(actor, WORKER);
        return mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("status", OPEN)
            .orderByAsc("id"));
    }

    // 本人任务：按负责人过滤，id 降序。
    public List<WorkOrder> tasks(AuthService.Actor actor) {
        identity.require(actor, WORKER);
        return mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("worker_id", actor.id())
            .orderByDesc("id"));
    }

    // 抢单：UPDATE 时同时校验 id 与原状态，只有一条能成功，其余返回 409。
    // 并发唯一胜者 = WHERE id=? AND status='OPEN' 的条件更新；
    // 事务边界：@Transactional 内完成"条件更新 + CLAIM 事件"，失败抛异常则整体回滚、不追加历史。
    @Transactional
    public WorkOrder claim(AuthService.Actor actor, long id) {
        identity.require(actor, WORKER);
        find(id);
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("status", OPEN)
            .set("status", ASSIGNED)
            .set("worker_id", actor.id())
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            LOG.warn("抢单失败：工单 {} 已被抢走或状态已变化，维修员 {}", id, actor.id());
            throw new ResponseStatusException(CONFLICT, "工单状态已变化");
        }
        log(id, actor.id(), "CLAIM", ASSIGNED, "维修员 " + actor.id());
        LOG.info("维修员 {} 抢单成功，工单 {}", actor.id(), id);
        return find(id);
    }

    // 维修员评分榜：一条聚合 SQL 查出各维修员评价统计，再按平均分降序（无评价排后面）。
    public List<WorkerRating> workerBoard() {
        Map<Long, WorkerRating> stats = reviewMapper.aggregateByWorker().stream()
            .collect(Collectors.toMap(WorkerRating::workerId, r -> r, (a, b) -> a));
        return identity.workers().stream()
            .map(w -> normalize(w.id(), stats.get(w.id())))
            .sorted(Comparator.comparingDouble(WorkerRating::averageRating).reversed()
                .thenComparingLong(WorkerRating::workerId))
            .toList();
    }

    public WorkOrder start(AuthService.Actor actor, long id, String note) {
        return progress(actor, id, IN_PROGRESS, note);
    }

    public WorkOrder finish(AuthService.Actor actor, long id, String note) {
        return progress(actor, id, DONE, note);
    }

    // 开工/完工共用：校验负责人归属，按目标状态推导原状态做条件更新，成功后记事件。
    // 条件 = WHERE id=? AND worker_id=? AND status=<原状态>，状态机约束由数据库条件兜底；
    // 事务边界：@Transactional 内完成"条件更新 + START/FINISH 事件"，rows=0（409）时不写历史。
    @Transactional
    public WorkOrder progress(AuthService.Actor actor, long id, WorkOrder.Status to, String note) {
        identity.require(actor, WORKER);
        WorkOrder order = find(id);
        if (order.workerId == null || order.workerId != actor.id()) {
            throw new ResponseStatusException(FORBIDDEN, "只能更新本人负责的工单");
        }
        WorkOrder.Status from = to == IN_PROGRESS ? ASSIGNED : IN_PROGRESS;
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("worker_id", actor.id())
            .eq("status", from)
            .set("status", to)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            LOG.warn("状态流转失败：工单 {} 当前状态不是 {}，维修员 {}", id, from, actor.id());
            throw new ResponseStatusException(CONFLICT, "工单状态已变化");
        }
        log(id, actor.id(), to == IN_PROGRESS ? "START" : "FINISH", to, note);
        LOG.info("维修员 {} 将工单 {} 更新为 {}", actor.id(), id, to);
        return find(id);
    }

    // 历史查询：报修学生本人或当前负责人可查，按事件 id 升序。
    public List<OrderEvent> history(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单历史");
        return eventMapper.selectList(new QueryWrapper<OrderEvent>()
            .eq("order_id", id)
            .orderByAsc("id"));
    }

    // 工单详情：报修学生本人或当前负责人可查。
    public WorkOrder detail(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单");
        return order;
    }

    // 评价：仅报修学生本人、仅 DONE 状态、每单只能一次（唯一索引兜底并发）。
    @Transactional
    public OrderReview review(AuthService.Actor actor, long id, CreateReviewRequest input) {
        identity.require(actor, STUDENT);
        WorkOrder order = find(id);
        if (order.studentId != actor.id()) {
            throw new ResponseStatusException(FORBIDDEN, "只能评价本人的工单");
        }
        if (order.status != DONE) {
            throw new ResponseStatusException(CONFLICT, "工单尚未完成，不能评价");
        }
        OrderReview review = new OrderReview();
        review.orderId = id;
        review.studentId = actor.id();
        review.rating = input.rating();
        review.comment = input.comment() == null ? null : input.comment().strip();
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(CONFLICT, "该工单已评价");
        }
        log(id, actor.id(), "REVIEW", DONE, "评分 " + input.rating() + " 星");
        LOG.info("学生 {} 评价工单 {}：{} 星", actor.id(), id, input.rating());
        return reviewMapper.selectById(review.id);
    }

    // 查看评价：报修学生本人或当前负责人可查。
    public OrderReview reviewOf(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单评价");
        OrderReview review = reviewMapper.selectOne(new QueryWrapper<OrderReview>().eq("order_id", id));
        if (review == null) {
            throw new ResponseStatusException(NOT_FOUND, "该工单还没有评价");
        }
        return review;
    }

    // 评分统计：由数据库按维修员聚合（一条 SQL），不再先查工单 id 再 IN 查询。
    public WorkerRating workerRating(long workerId) {
        return normalize(workerId, reviewMapper.aggregateForWorker(workerId));
    }

    private static WorkerRating normalize(long workerId, WorkerRating raw) {
        if (raw == null) {
            return new WorkerRating(workerId, 0, 0.0);
        }
        long count = raw.reviewCount();
        double avg = count == 0 ? 0.0 : Math.round(raw.averageRating() * 10) / 10.0;
        return new WorkerRating(workerId, count, avg);
    }

    // 学生本人或当前负责人可访问该工单（详情/历史/评价共用）。
    private void requireParticipant(WorkOrder order, AuthService.Actor actor, String message) {
        boolean allowed = switch (actor.role()) {
            case STUDENT -> order.studentId == actor.id();
            case WORKER -> order.workerId != null && order.workerId == actor.id();
            case ADMIN -> true;
        };
        if (!allowed) {
            throw new ResponseStatusException(FORBIDDEN, message);
        }
    }

    private WorkOrder find(long id) {
        WorkOrder order = mapper.selectById(id);
        if (order == null) throw new ResponseStatusException(NOT_FOUND, "工单不存在");
        return order;
    }

    // 统一记录历史：事件编号与时间由数据库生成，四类业务操作共用。
    private void log(long orderId, long actorId, String action,
                     WorkOrder.Status status, String note) {
        OrderEvent event = new OrderEvent();
        event.orderId = orderId;
        event.actorId = actorId;
        event.action = action;
        event.status = status;
        event.note = note;
        eventMapper.insert(event);
    }

}