package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.dto.CreateCommentRequest;
import com.example.dto.CreateOrderRequest;
import com.example.dto.CreateReviewRequest;
import com.example.dto.OrderCommentView;
import com.example.dto.WorkerRating;
import com.example.dto.WorkerRatingStat;
import com.example.entity.AppUser;
import com.example.entity.OrderComment;
import com.example.entity.OrderEvent;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.mapper.AppUserMapper;
import com.example.mapper.OrderCommentMapper;
import com.example.mapper.OrderEventMapper;
import com.example.mapper.OrderMapper;
import com.example.mapper.OrderReviewMapper;
import com.example.security.AuthService;
import java.util.ArrayList;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

/**
 * 工单业务核心服务：上接 OrderController，下接 OrderMapper；
 * 负责工单的创建、接单、状态流转、评价、返修、改派、留言等逻辑。
 * 学生编号只来自身份对象（AuthService.Actor），不接受客户端传入。
 */
@Service
public class OrderService {
    private static final Logger LOG = LoggerFactory.getLogger(OrderService.class);

    /** 工单表访问入口。 */
    private final OrderMapper mapper;
    /** 工单流转事件表访问入口（用于记录操作历史）。 */
    private final OrderEventMapper eventMapper;
    /** 工单评价表访问入口。 */
    private final OrderReviewMapper reviewMapper;
    /** 工单留言表访问入口。 */
    private final OrderCommentMapper commentMapper;
    /** 账号与认证服务：获取角色、维修员技能等。 */
    private final AuthService identity;
    /** 站内通知服务：状态流转时通知学生或维修员。 */
    private final NotificationService notifications;
    /** 账号表访问入口：校验改派目标与批量回填展示名。 */
    private final AppUserMapper userMapper;
    private final DispatchService dispatch;
    private final RepairSkills skills;

    /** 构造并注入工单业务所需的 Mapper 与各项服务。 */
    public OrderService(OrderMapper mapper, OrderEventMapper eventMapper,
                        OrderReviewMapper reviewMapper, OrderCommentMapper commentMapper,
                        AuthService identity, NotificationService notifications,
                        AppUserMapper userMapper, DispatchService dispatch, RepairSkills skills) {
        this.mapper = mapper;
        this.eventMapper = eventMapper;
        this.reviewMapper = reviewMapper;
        this.commentMapper = commentMapper;
        this.identity = identity;
        this.notifications = notifications;
        this.userMapper = userMapper;
        this.dispatch = dispatch;
        this.skills = skills;
    }

    /**
     * 创建工单：仅学生可调用；学生编号取自当前登录身份，priority 为空时默认为 NORMAL；
     * 提交后写入一条 CREATE 事件并返回带展示名的工单。
     */
    @Transactional
    public WorkOrder create(AuthService.Actor actor, CreateOrderRequest input) {
        identity.require(actor, STUDENT);
        WorkOrder order = new WorkOrder();
        order.studentId = actor.id();
        order.category = input.category();
        if (input.skillId() != null) {
            if (order.category != WorkOrder.Category.OTHER) {
                throw new ResponseStatusException(BAD_REQUEST, "只有其他类别需要选择具体维修技能");
            }
            order.skillId = skills.require(input.skillId()).id();
        }
        if (order.category == WorkOrder.Category.OTHER && order.skillId == null) {
            order.skillRequest = blankToNull(input.skillRequest());
            if (order.skillRequest != null) order.skillId = skills.findTerm(order.skillRequest);
        }
        order.priority = input.priority() == null ? WorkOrder.Priority.NORMAL : input.priority();
        // 文本字段统一去除首尾空白，可选字段为空串时转为 null。
        order.room = input.room().strip();
        order.contactPhone = blankToNull(input.contactPhone());
        order.expectTime = blankToNull(input.expectTime());
        order.description = input.description().strip();
        order.priority = IncidentPriority.raise(order.priority, order.description);
        mapper.insert(order);
        order.status = OPEN;
        log(order.id, actor.id(), "CREATE", WorkOrder.Status.OPEN, "提交报修");
        dispatch.initialize(order);
        LOG.info("学生 {} 提交报修，工单 {}", actor.id(), order.id);
        return find(order.id);
    }

    /** 查询当前学生自己提交的全部工单，按 id 倒序（最新在前）。 */
    public List<WorkOrder> mine(AuthService.Actor actor) {
        identity.require(actor, STUDENT);
        List<WorkOrder> list = mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("student_id", actor.id())
            .orderByDesc("id"));
        decorateOrders(list);
        return list;
    }

    // 仅处在抢单窗口内的普通和紧急工单进入待接池。
    public List<WorkOrder> available(AuthService.Actor actor) {
        identity.require(actor, WORKER);
        List<WorkOrder> list = mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("status", OPEN)
            .isNull("dispatch_state")
            .and(q -> q.in("priority", WorkOrder.Priority.NORMAL, WorkOrder.Priority.URGENT)
                .gt("response_due_at", LocalDateTime.now()))
            .apply(OrderMapper.MATCH, actor.id())
            .last("ORDER BY FIELD(priority,'URGENT','NORMAL'), id ASC"));
        decorateOrders(list);
        return list;
    }

    /** 查询当前维修员负责的工单，按 id 倒序（最新在前）。 */
    public List<WorkOrder> tasks(AuthService.Actor actor) {
        identity.require(actor, WORKER);
        List<WorkOrder> list = mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("worker_id", actor.id())
            .last("ORDER BY CASE WHEN dispatch_state='OFFERED' THEN 0 ELSE 1 END, "
                + "FIELD(priority,'CRITICAL','URGENT','NORMAL'), id DESC"));
        decorateOrders(list);
        return list;
    }

    /**
     * 抢单：UPDATE 时同时校验 id 与原状态，只有一条能成功，其余返回 409。
     * 并发唯一胜者 = WHERE id=? AND status='OPEN' 的条件更新；
     * 事务边界：@Transactional 内完成"条件更新 + CLAIM 事件"，失败抛异常则整体回滚、不追加历史。
     */
    @Transactional
    public WorkOrder claim(AuthService.Actor actor, long id) {
        identity.require(actor, WORKER);
        WorkOrder order = find(id);
        LocalDateTime now = LocalDateTime.now();
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("status", OPEN)
            .isNull("dispatch_state")
            .and(q -> q.in("priority", WorkOrder.Priority.NORMAL, WorkOrder.Priority.URGENT)
                .apply("response_due_at > CURRENT_TIMESTAMP(6)"))
            .apply(OrderMapper.MATCH, actor.id())
            .set("status", ASSIGNED)
            .set("worker_id", actor.id())
            .set("responded_at", now)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            if (!mapper.canHandle(actor.id(), id)) {
                throw new ResponseStatusException(FORBIDDEN, "工单需要的技能不在你的擅长范围");
            }
            LOG.warn("抢单失败：工单 {} 已被抢走或状态已变化，维修员 {}", id, actor.id());
            throw new ResponseStatusException(CONFLICT, "工单状态已变化或抢单已超时，请刷新待接池");
        }
        log(id, actor.id(), "CLAIM", ASSIGNED, "维修员 " + actor.id());
        notifications.send(order.studentId, "CLAIMED", id, "维修员 " + actor.name() + " 接了你的工单");
        LOG.info("维修员 {} 抢单成功，工单 {}", actor.id(), id);
        return find(id);
    }

    /**
     * 维修员评分榜：评价统计由一条聚合 SQL 查出，再按最新评价排序：
     * 有评价优先 → 平均分高优先 → 同分时评价数多优先 → 仍相同按编号升序；可按擅长类别筛选。
     */
    public List<WorkerRating> workerBoard(String category) {
        Map<Long, WorkerRatingStat> stats = reviewMapper.aggregateByWorker().stream()
            .collect(Collectors.toMap(WorkerRatingStat::workerId, r -> r, (a, b) -> a));
        return identity.workers().stream()
            .map(w -> buildRating(w.id(), w.name(), stats.get(w.id())))
            .filter(w -> category == null || category.isBlank() || w.skills().contains(category))
            .sorted(Comparator.comparing((WorkerRating w) -> w.reviewCount() > 0).reversed()
                .thenComparing(Comparator.comparingDouble(WorkerRating::averageRating).reversed())
                .thenComparing(Comparator.comparingLong(WorkerRating::reviewCount).reversed())
                .thenComparingLong(WorkerRating::workerId))
            .toList();
    }

    @Transactional
    public WorkOrder start(AuthService.Actor actor, long id, String note) {
        return progress(actor, id, IN_PROGRESS, note);
    }

    @Transactional
    public WorkOrder finish(AuthService.Actor actor, long id, String note) {
        return progress(actor, id, DONE, note);
    }

    /**
     * 开工 / 完工共用：校验负责人归属，按目标状态推导原状态做条件更新，成功后记事件。
     * 条件 = WHERE id=? AND worker_id=? AND status=<原状态>，状态机约束由数据库条件兜底；
     * 事务边界：@Transactional 内完成"条件更新 + START/FINISH 事件"，rows=0（409）时不写历史。
     */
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
            .isNull("dispatch_state")
            .set("status", to)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            LOG.warn("状态流转失败：工单 {} 当前状态不是 {}，维修员 {}", id, from, actor.id());
            throw new ResponseStatusException(CONFLICT, "工单状态已变化");
        }
        log(id, actor.id(), to == IN_PROGRESS ? "START" : "FINISH", to, note);
        notifications.send(order.studentId, to == IN_PROGRESS ? "STARTED" : "FINISHED", id,
            to == IN_PROGRESS ? "维修员已开工：" + note : "维修员已完工：" + note);
        LOG.info("维修员 {} 将工单 {} 更新为 {}", actor.id(), id, to);
        return find(id);
    }

    /** 历史查询：报修学生本人或当前负责人可查，按事件 id 升序。 */
    public List<OrderEvent> history(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单历史");
        return eventMapper.selectList(new QueryWrapper<OrderEvent>()
            .eq("order_id", id)
            .orderByAsc("id"));
    }

    /** 工单详情：报修学生本人或当前负责人可查。 */
    public WorkOrder detail(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单");
        return order;
    }

    /** 评价：仅报修学生本人、仅 DONE 状态、每单只能一次（唯一索引兜底并发）。 */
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
        // order_id 上有唯一索引，并发重复评价由数据库捕获后转成 409。
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(CONFLICT, "该工单已评价");
        }
        log(id, actor.id(), "REVIEW", DONE, "评分 " + input.rating() + " 星");
        notifications.send(order.workerId, "REVIEWED", id,
            "报修学生给你的维修打了 " + input.rating() + " 星");
        LOG.info("学生 {} 评价工单 {}：{} 星", actor.id(), id, input.rating());
        return reviewMapper.selectById(review.id);
    }

    /** 查看评价：报修学生本人或当前负责人可查。 */
    public OrderReview reviewOf(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单评价");
        OrderReview review = reviewMapper.selectOne(new QueryWrapper<OrderReview>().eq("order_id", id));
        if (review == null) {
            throw new ResponseStatusException(NOT_FOUND, "该工单还没有评价");
        }
        return review;
    }

    /** 取消：仅报修学生本人、仅无人接单的 OPEN 单；记 CANCEL 事件，不发通知（此时无负责人）。 */
    @Transactional
    public WorkOrder cancel(AuthService.Actor actor, long id) {
        identity.require(actor, STUDENT);
        WorkOrder order = find(id);
        if (order.studentId != actor.id()) {
            throw new ResponseStatusException(FORBIDDEN, "只能取消本人的工单");
        }
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("status", OPEN)
            .set("status", CANCELLED)
            .set("dispatch_state", null)
            .set("dispatch_paused", false)
            .set("next_dispatch_at", null)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            throw new ResponseStatusException(CONFLICT, "工单状态已变化，不能取消");
        }
        log(id, actor.id(), "CANCEL", CANCELLED, "学生取消报修");
        return find(id);
    }

    /** 催单：报修学生本人提醒当前负责人；只记事件与通知，不改状态。 */
    @Transactional
    public WorkOrder remind(AuthService.Actor actor, long id) {
        identity.require(actor, STUDENT);
        WorkOrder order = find(id);
        if (order.studentId != actor.id()) {
            throw new ResponseStatusException(FORBIDDEN, "只能催本人的工单");
        }
        if (order.status != ASSIGNED && order.status != IN_PROGRESS) {
            throw new ResponseStatusException(CONFLICT, "只有已接单或维修中的工单才能催单");
        }
        log(id, actor.id(), "REMIND", order.status, "学生催单");
        notifications.send(order.workerId, "REMINDED", id, "工单 #" + id + " 被报修学生催单，请尽快处理");
        return order;
    }

    /** 返修：已完成且尚未评价的工单，报修学生可申请返修 → 状态回到维修中，由原负责人继续处理。 */
    @Transactional
    public WorkOrder reopen(AuthService.Actor actor, long id, String note) {
        identity.require(actor, STUDENT);
        WorkOrder order = find(id);
        if (order.studentId != actor.id()) {
            throw new ResponseStatusException(FORBIDDEN, "只能对本人报修的工单申请返修");
        }
        Long reviewed = reviewMapper.selectCount(new QueryWrapper<OrderReview>().eq("order_id", id));
        if (reviewed != null && reviewed > 0) {
            throw new ResponseStatusException(CONFLICT, "工单已评价，不能申请返修");
        }
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("student_id", actor.id())
            .eq("status", DONE)
            .set("status", IN_PROGRESS)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            throw new ResponseStatusException(CONFLICT, "只有已完成且未评价的工单才能申请返修");
        }
        String reason = (note == null || note.isBlank()) ? "学生申请返修" : note.strip();
        log(id, actor.id(), "REOPEN", IN_PROGRESS, reason);
        notifications.send(order.workerId, "REOPENED", id,
            "报修学生申请返修工单 #" + id + "：" + reason);
        return find(id);
    }

    /** 改派：管理员更换已接单 / 维修中工单的负责人；通知新旧维修员。 */
    @Transactional
    public WorkOrder reassign(AuthService.Actor actor, long id, long workerId) {
        identity.require(actor, ADMIN);
        WorkOrder order = mapper.lock(id);
        if (order == null) throw new ResponseStatusException(NOT_FOUND, "工单不存在");
        if (order.status == OPEN || order.dispatchState == WorkOrder.DispatchState.OFFERED) {
            return dispatch.manualAssign(actor, id, workerId);
        }
        AppUser target = userMapper.selectById(workerId);
        if (target == null) {
            throw new ResponseStatusException(NOT_FOUND, "目标账号不存在");
        }
        if (!"WORKER".equals(target.role) || !Boolean.TRUE.equals(target.enabled)) {
            throw new ResponseStatusException(BAD_REQUEST, "只能改派给启用状态的维修员账号");
        }
        long oldWorker = order.workerId == null ? 0 : order.workerId;
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .in("status", ASSIGNED, IN_PROGRESS)
            .isNull("dispatch_state")
            .apply(OrderMapper.MATCH, workerId)
            .set("worker_id", workerId)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            if (!mapper.canHandle(workerId, id)) {
                throw new ResponseStatusException(BAD_REQUEST, "该维修员的技能与工单不匹配");
            }
            throw new ResponseStatusException(CONFLICT, "工单状态已变化，不能改派");
        }
        log(id, actor.id(), "REASSIGN", order.status, "管理员改派：#" + oldWorker + " → #" + workerId);
        if (oldWorker != 0 && oldWorker != workerId) {
            notifications.send(oldWorker, "REASSIGNED", id, "工单 #" + id + " 已被管理员改派，不再由你负责");
        }
        if (oldWorker != workerId) {
            notifications.send(workerId, "REASSIGNED", id, "管理员把工单 #" + id + " 指派给你");
        }
        return find(id);
    }

    /** 工单留言：参与者（报修学生 / 当前负责人 / 管理员）可读可写，留言后通知对方。 */
    @Transactional
    public OrderCommentView addComment(AuthService.Actor actor, long id, CreateCommentRequest input) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权在该工单留言");
        String content = input.content().strip();
        OrderComment comment = new OrderComment();
        comment.orderId = id;
        comment.authorId = actor.id();
        comment.authorRole = actor.role().name();
        comment.content = content;
        commentMapper.insert(comment);
        OrderComment saved = commentMapper.selectById(comment.id);
        String preview = content.length() > 60 ? content.substring(0, 60) + "…" : content;
        switch (actor.role()) {
            case STUDENT -> {
                if (order.workerId != null) {
                    notifications.send(order.workerId, "COMMENT", id, actor.name() + " 留言（工单 #" + id + "）：" + preview);
                }
            }
            case WORKER -> notifications.send(order.studentId, "COMMENT", id,
                actor.name() + " 留言（工单 #" + id + "）：" + preview);
            case ADMIN -> {
                notifications.send(order.studentId, "COMMENT", id, "管理员留言（工单 #" + id + "）：" + preview);
                if (order.workerId != null) {
                    notifications.send(order.workerId, "COMMENT", id, "管理员留言（工单 #" + id + "）：" + preview);
                }
            }
        }
        return new OrderCommentView(saved.id, saved.authorId, actor.name(), saved.authorRole,
            saved.content, saved.createdAt);
    }

    /** 查询某工单的全部留言，按 id 升序，并批量回填作者展示名。 */
    public List<OrderCommentView> comments(AuthService.Actor actor, long id) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, "无权查看该工单留言");
        List<OrderComment> list = commentMapper.selectList(new QueryWrapper<OrderComment>()
            .eq("order_id", id)
            .orderByAsc("id"));
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> ids = new HashSet<>();
        for (OrderComment c : list) ids.add(c.authorId);
        Map<Long, String> names = namesOf(ids);
        List<OrderCommentView> views = new ArrayList<>(list.size());
        for (OrderComment c : list) {
            views.add(new OrderCommentView(c.id, c.authorId,
                names.getOrDefault(c.authorId, "用户#" + c.authorId),
                c.authorRole, c.content, c.createdAt));
        }
        return views;
    }

    /** 评分统计：评价聚合由数据库一条 SQL 完成，再补充维修员展示名与擅长类别。 */
    public WorkerRating workerRating(long workerId) {
        AppUser worker = userMapper.selectById(workerId);
        String name = worker == null ? "用户#" + workerId : worker.displayName;
        return buildRating(workerId, name, reviewMapper.aggregateForWorker(workerId));
    }

    /** 根据聚合统计结果组装维修员评分视图；无评价时平均分为 0，平均分保留一位小数。 */
    private WorkerRating buildRating(long workerId, String name, WorkerRatingStat raw) {
        long count = raw == null ? 0 : raw.reviewCount();
        double avg = count == 0 ? 0.0 : Math.round(raw.averageRating() * 10) / 10.0;
        return new WorkerRating(workerId, name, count, avg,
            identity.skillsOf(workerId), identity.skillNoteOf(workerId));
    }

    /** 批量回填学生 / 维修员展示名与评价状态（公开给管理员列表复用）。 */
    public void decorateOrders(List<WorkOrder> list) {
        if (list == null || list.isEmpty()) return;
        Map<Long, String> skillNames = list.stream().anyMatch(o -> o.skillId != null)
            ? skills.list().stream().collect(Collectors.toMap(RepairSkills.Skill::id, RepairSkills.Skill::name)) : Map.of();
        Set<Long> ids = new HashSet<>();
        for (WorkOrder o : list) {
            ids.add(o.studentId);
            if (o.workerId != null) ids.add(o.workerId);
        }
        Map<Long, String> names = namesOf(ids);
        for (WorkOrder o : list) {
            o.skillName = o.skillId == null ? null : skillNames.get(o.skillId);
            o.studentName = names.getOrDefault(o.studentId, "用户#" + o.studentId);
            o.workerName = o.workerId == null ? null : names.getOrDefault(o.workerId, "用户#" + o.workerId);
        }
        // 回填评价状态（是否已评价 + 星级），前端据此显示"待评价 / 查看评价"。
        List<Long> orderIds = new ArrayList<>();
        for (WorkOrder o : list) {
            if (o.id != null) orderIds.add(o.id);
        }
        if (!orderIds.isEmpty()) {
            Map<Long, Integer> ratings = new HashMap<>();
            for (OrderReview r : reviewMapper.selectList(new QueryWrapper<OrderReview>().in("order_id", orderIds))) {
                ratings.put(r.orderId, r.rating);
            }
            for (WorkOrder o : list) {
                Integer rt = ratings.get(o.id);
                o.reviewed = rt != null;
                o.rating = rt;
            }
        }
    }

    /** 批量把账号编号映射为显示名；编号集合为空时直接返回空 Map。 */
    private Map<Long, String> namesOf(Set<Long> ids) {
        Map<Long, String> names = new HashMap<>();
        if (ids.isEmpty()) return names;
        for (AppUser u : userMapper.selectBatchIds(ids)) {
            names.put(u.id, u.displayName);
        }
        return names;
    }

    /** 权限判断：报修学生本人、当前负责人或管理员可访问该工单（详情 / 历史 / 评价共用）。 */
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

    /** 参与者校验的公开入口：照片上传 / 列表等跨服务复用；工单不存在时返回 404。 */
    public WorkOrder assertParticipant(AuthService.Actor actor, long id, String message) {
        WorkOrder order = find(id);
        requireParticipant(order, actor, message);
        return order;
    }

    /** 按编号查工单，不存在返回 404，并回填展示名与评价状态。 */
    private WorkOrder find(long id) {
        WorkOrder order = mapper.selectById(id);
        if (order == null) throw new ResponseStatusException(NOT_FOUND, "工单不存在");
        decorateOrders(List.of(order));
        return order;
    }

    /** 统一记录历史：事件编号与时间由数据库生成，四类业务操作共用。 */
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

    /** 字符串去空白；空字符串或 null 统一转为 null。 */
    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.strip();
    }
}
