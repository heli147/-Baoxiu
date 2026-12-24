package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.entity.AppUser;
import com.example.entity.OrderEvent;
import com.example.entity.WorkOrder;
import com.example.entity.WorkOrder.Priority;
import com.example.mapper.AppUserMapper;
import com.example.mapper.OrderEventMapper;
import com.example.mapper.OrderMapper;
import com.example.security.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import static com.example.entity.WorkOrder.DispatchState.*;
import static com.example.entity.WorkOrder.Priority.*;
import static com.example.entity.WorkOrder.Status.*;
import static com.example.security.AuthService.Role.*;
import static org.springframework.http.HttpStatus.*;

@Service
public class DispatchService {
    private final OrderMapper orders;
    private final AppUserMapper users;
    private final OrderEventMapper events;
    private final NotificationService notifications;
    private final AuthService auth;
    private final RepairSkills skills;
    private final long urgentSeconds;
    private final long confirmSeconds;

    public DispatchService(OrderMapper orders, AppUserMapper users, OrderEventMapper events,
                           NotificationService notifications, AuthService auth, RepairSkills skills,
                           @Value("${repair.dispatch.urgent-seconds:1800}") long urgentSeconds,
                           @Value("${repair.dispatch.confirm-seconds:300}") long confirmSeconds) {
        this.orders = orders;
        this.users = users;
        this.events = events;
        this.notifications = notifications;
        this.auth = auth;
        this.skills = skills;
        this.urgentSeconds = Math.max(1, urgentSeconds);
        this.confirmSeconds = Math.max(1, confirmSeconds);
    }

    // Called inside the order creation transaction, before the order is visible to other requests.
    public void initialize(WorkOrder order) {
        if (order.category == WorkOrder.Category.OTHER && order.skillId == null) {
            markManual(order, "需确认具体维修技能");
            return;
        }
        if (order.priority == NORMAL) {
            if (orders.matchingWorkers(order.category.name(), order.skillId) == 0) markManual(order, "暂无启用且技能匹配的维修员");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        order.responseDueAt = now.plusSeconds(order.priority == CRITICAL ? confirmSeconds : urgentSeconds);
        orders.update(null, change(order).set("response_due_at", order.responseDueAt));
        if (order.priority == CRITICAL) {
            notifyAdmins(order, "特急工单已提交，系统正在安排值班维修员");
            route(order, now, "没有符合条件的值班维修员");
        } else {
            List<AppUser> workers = dutyWorkers();
            List<AppUser> qualified = workers.stream().filter(worker -> orders.canHandle(worker.id, order.id)).toList();
            for (AppUser worker : qualified) {
                notify(worker.id, order, "紧急工单已进入待接池，请在截止前响应");
            }
        }
    }

    public List<WorkOrder> dueOrders() {
        LocalDateTime now = LocalDateTime.now();
        return orders.selectList(new QueryWrapper<WorkOrder>()
            .and(q -> q.eq("status", OPEN).isNull("dispatch_state")
                .and(open -> open.eq("priority", CRITICAL).or()
                    .eq("priority", URGENT).and(u -> u.isNull("response_due_at").or().le("response_due_at", now)))
                .or().eq("status", ASSIGNED).eq("dispatch_state", OFFERED).le("offer_due_at", now))
            .orderByAsc("id").last("LIMIT 100"));
    }

    @Transactional
    public void processDue(long id) {
        WorkOrder order = locked(id);
        LocalDateTime now = LocalDateTime.now();
        if (order.status == OPEN && order.dispatchState == null) {
            if (order.responseDueAt == null && order.priority != NORMAL) {
                initialize(order);
            } else if (order.priority == CRITICAL || (order.priority == URGENT && !order.responseDueAt.isAfter(now))) {
                if (order.priority == URGENT) {
                    event(order, 0, "POOL_LATE", "紧急抢单窗口已结束");
                    notifyAdmins(order, "紧急单抢单超时，系统正在安排值班维修员");
                }
                route(order, now, "抢单窗口已超时，当前没有合适的值班维修员");
            }
        } else if (order.status == ASSIGNED && order.dispatchState == OFFERED && !order.offerDueAt.isAfter(now)) {
            event(order, order.workerId, "OFFER_LATE", "派单确认超时");
            notify(order.workerId, order, "确认超时，系统已收回派单");
            notifyAdmins(order, "维修员确认超时，系统正在重新调度");
            route(order, now, "所有符合条件的维修员均已尝试，需人工调度");
        }
    }

    @Transactional
    public WorkOrder respond(AuthService.Actor actor, long id, boolean accept, String reason) {
        auth.require(actor, WORKER);
        WorkOrder order = locked(id);
        if (order.status != ASSIGNED || order.dispatchState != OFFERED || !Long.valueOf(actor.id()).equals(order.workerId)) {
            throw new ResponseStatusException(CONFLICT, "此派单已变化，请刷新任务");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!order.offerDueAt.isAfter(now)) throw new ResponseStatusException(CONFLICT, "派单已超时");
        if (accept) {
            int changed = orders.update(null, change(order).apply(OrderMapper.MATCH, actor.id())
                .set("dispatch_state", null).set("offer_due_at", null).set("responded_at", now));
            if (changed == 0) throw new ResponseStatusException(BAD_REQUEST, "你的技能已变更，请拒绝此派单以便重新安排");
            event(order, actor.id(), "OFFER_ACCEPT", "维修员确认接单");
            notify(order.studentId, order, "维修员已确认接单");
        } else {
            if (reason == null || reason.isBlank() || reason.length() > 160) {
                throw new ResponseStatusException(BAD_REQUEST, "请填写 1 至 160 字的无法处理原因");
            }
            event(order, actor.id(), "OFFER_REJECT", reason.strip());
            route(order, now, "当前没有其他符合条件的值班维修员");
        }
        return orders.selectById(id);
    }

    // Used for elevated orders that are waiting for dispatch or confirmation.
    @Transactional
    public WorkOrder manualAssign(AuthService.Actor actor, long id, long workerId) {
        auth.require(actor, ADMIN);
        WorkOrder order = locked(id);
        if (!(order.status == OPEN || order.dispatchState == OFFERED)) {
            throw new ResponseStatusException(CONFLICT, "该工单已进入处理，请刷新后改派");
        }
        AppUser worker = users.selectById(workerId);
        if (worker == null || !Boolean.TRUE.equals(worker.enabled) || !"WORKER".equals(worker.role)) {
            throw new ResponseStatusException(BAD_REQUEST, "请选择已启用的维修员");
        }
        if (!offer(order, worker, LocalDateTime.now(), "管理员派单")) {
            throw new ResponseStatusException(BAD_REQUEST, "该维修员的技能与工单不匹配");
        }
        return orders.selectById(id);
    }

    @Transactional
    public WorkOrder changePriority(AuthService.Actor actor, long id, Priority priority, String reason) {
        auth.require(actor, ADMIN);
        WorkOrder order = locked(id);
        if (order.status != OPEN && order.dispatchState != OFFERED) {
            throw new ResponseStatusException(CONFLICT, "仅尚未确认接单的工单可以调整等级");
        }
        if (order.priority == priority) return order;
        if (reason == null || reason.isBlank() || reason.length() > 160) {
            throw new ResponseStatusException(BAD_REQUEST, "请填写 1 至 160 字的调整原因");
        }
        Priority previous = order.priority;
        if (order.dispatchState == OFFERED) {
            notify(order.workerId, order, "管理员调整了工单等级，原派单已收回");
        }
        order.priority = priority;
        order.status = OPEN;
        order.workerId = null;
        order.dispatchState = null;
        order.responseDueAt = null;
        orders.update(null, change(order).set("priority", priority)
            .set("status", OPEN).set("worker_id", null).set("response_due_at", null)
            .set("offer_due_at", null).set("dispatch_state", null));
        event(order, actor.id(), "PRIORITY", previous + " → " + priority + "：" + reason.strip());
        notify(order.studentId, order, "管理员调整了紧急程度，请查看详情");
        initialize(order);
        return orders.selectById(id);
    }

    @Transactional
    public WorkOrder changeSkill(AuthService.Actor actor, long id, long skillId) {
        auth.require(actor, ADMIN);
        WorkOrder order = locked(id);
        boolean active = order.status == ASSIGNED || order.status == IN_PROGRESS;
        if (order.category != WorkOrder.Category.OTHER || !(order.status == OPEN || active)) {
            throw new ResponseStatusException(CONFLICT, "此工单当前不可设置维修技能");
        }
        var skill = skills.require(skillId);
        if (active && order.dispatchState != OFFERED) {
            if (order.skillId != null) throw new ResponseStatusException(CONFLICT, "已接单的工单只能补录缺失技能");
            orders.update(null, change(order).set("skill_id", skill.id()));
            event(order, actor.id(), "SKILL", "补录维修技能 " + skill.name());
            return orders.selectById(id);
        }
        if (Long.valueOf(skill.id()).equals(order.skillId)) return order;
        if (order.workerId != null) notify(order.workerId, order, "工单维修技能已调整，原派单已收回");
        orders.update(null, change(order).set("skill_id", skill.id()).set("status", OPEN)
            .set("dispatch_state", null).set("worker_id", null).set("response_due_at", null).set("offer_due_at", null));
        order.skillId = skill.id();
        order.dispatchState = null;
        order.status = OPEN;
        order.workerId = null;
        order.responseDueAt = null;
        event(order, actor.id(), "SKILL", "维修技能已设为 " + skill.name());
        notify(order.studentId, order, "已确认工单所需维修技能：" + skill.name());
        initialize(order);
        return orders.selectById(id);
    }

    public List<WorkOrder> retryableManualOrders() {
        return orders.selectList(new QueryWrapper<WorkOrder>().eq("status", OPEN).eq("dispatch_state", MANUAL)
            .apply(OrderMapper.ELIGIBLE + """
                AND (work_order.priority='NORMAL' OR (u.on_duty AND NOT EXISTS (SELECT 1 FROM order_event e
                    WHERE e.order_id=work_order.id AND e.actor_id=u.id AND e.action='DISPATCH'))))
                """).orderByAsc("id").last("LIMIT 100"));
    }

    @Transactional
    public void retryManual(long id) {
        WorkOrder order = locked(id);
        if (order.status != OPEN || order.dispatchState != MANUAL) return;
        if (order.priority == NORMAL) {
            if (orders.matchingWorkers(order.category.name(), order.skillId) == 0) return;
            orders.update(null, change(order).set("dispatch_state", null));
            event(order, 0, "POOL_REOPEN", "已有符合技能的维修员，工单回到待接池");
            notify(order.studentId, order, "已有符合技能的维修员，工单已回到待接池");
        } else {
            route(order, LocalDateTime.now(), "暂无符合条件的值班维修员");
        }
    }

    public Map<String, Boolean> duty(AuthService.Actor actor, Boolean onDuty) {
        auth.require(actor, WORKER);
        if (onDuty != null) {
            users.update(null, new UpdateWrapper<AppUser>().eq("id", actor.id()).eq("role", "WORKER")
                .eq("enabled", true).set("on_duty", onDuty));
        }
        AppUser user = users.selectById(actor.id());
        if (user == null || !Boolean.TRUE.equals(user.enabled)) {
            throw new ResponseStatusException(FORBIDDEN, "当前账号不可值班");
        }
        return Map.of("onDuty", Boolean.TRUE.equals(user.onDuty));
    }

    public List<WorkerAvailability> roster(AuthService.Actor actor, Long orderId) {
        auth.require(actor, ADMIN);
        return users.selectList(new QueryWrapper<AppUser>().eq("role", "WORKER").eq("enabled", true)
                .orderByDesc("on_duty").orderByAsc("id")).stream()
            .filter(user -> orderId == null || orders.canHandle(user.id, orderId))
            .map(user -> new WorkerAvailability(user.id, user.displayName, user.username,
                Boolean.TRUE.equals(user.onDuty), orders.activeLoad(user.id), orders.skills(user.id),
                skills.names(user.id), orders.averageRating(user.id)))
            .toList();
    }

    public record WorkerAvailability(long id, String displayName, String username,
                                     boolean onDuty, long activeLoad, List<String> skills,
                                     List<String> otherSkills, double averageRating) {}

    private void route(WorkOrder order, LocalDateTime now, String failureReason) {
        // 普通单的人工邀约结束后恢复抢单，不自动邀约其他维修员。
        if (order.priority == NORMAL) {
            if (orders.matchingWorkers(order.category.name(), order.skillId) == 0) {
                markManual(order, "暂无启用且技能匹配的维修员");
            } else {
                orders.update(null, change(order).set("status", OPEN).set("worker_id", null)
                    .set("dispatch_state", null).set("offer_due_at", null));
                order.status = OPEN;
                event(order, 0, "POOL_REOPEN", "普通工单已回到待接池");
                notify(order.studentId, order, "普通工单已回到待接池");
            }
            return;
        }
        // 自动派单跳过已经收到过该工单派单的维修员。
        List<AppUser> workers = dutyWorkers();
        List<Candidate> candidates = workers.stream()
            .filter(candidate -> !candidate.id.equals(order.workerId))
            .filter(candidate -> !orders.wasOffered(order.id, candidate.id))
            .filter(candidate -> orders.canHandle(candidate.id, order.id))
            .map(candidate -> new Candidate(candidate, orders.activeLoad(candidate.id), orders.averageRating(candidate.id)))
            .sorted(Comparator.comparingLong(Candidate::load)
                .thenComparing(Comparator.comparingDouble(Candidate::rating).reversed())
                .thenComparing(candidate -> candidate.worker().id))
            .toList();
        for (Candidate candidate : candidates) {
            if (offer(order, candidate.worker(), now, "系统按技能、任务量和评分派单")) return;
        }
        if (order.dispatchState != MANUAL) markManual(order, failureReason);
    }

    private void markManual(WorkOrder order, String failureReason) {
        orders.update(null, change(order).set("status", OPEN).set("worker_id", null)
            .set("dispatch_state", MANUAL).set("offer_due_at", null));
        order.status = OPEN;
        order.dispatchState = MANUAL;
        order.workerId = null;
        event(order, 0, "MANUAL", failureReason);
        notifyAdmins(order, "待人工调度：" + failureReason);
        notify(order.studentId, order, "工单已转由管理员安排维修员");
    }

    private boolean offer(WorkOrder order, AppUser worker, LocalDateTime now, String reason) {
        Long previous = order.workerId;
        int changed = orders.update(null, change(order).apply(OrderMapper.MATCH, worker.id)
            .set("status", ASSIGNED).set("worker_id", worker.id)
            .set("dispatch_state", OFFERED).set("offer_due_at", now.plusSeconds(confirmSeconds)));
        if (changed == 0) return false;
        order.status = ASSIGNED;
        event(order, worker.id, "DISPATCH", reason);
        notify(worker.id, order, "收到派单，请尽快确认接单或说明无法处理的原因");
        notify(order.studentId, order, "已发出派单，等待维修员确认");
        if (previous != null && !previous.equals(worker.id) && reason.equals("管理员派单")) {
            notify(previous, order, "管理员已将派单转给其他维修员");
        }
        return true;
    }

    private List<AppUser> dutyWorkers() {
        return users.selectList(new QueryWrapper<AppUser>().eq("role", "WORKER")
            .eq("enabled", true).eq("on_duty", true));
    }

    private WorkOrder locked(long id) {
        WorkOrder order = orders.lock(id);
        if (order == null) throw new ResponseStatusException(NOT_FOUND, "工单不存在");
        return order;
    }

    private UpdateWrapper<WorkOrder> change(WorkOrder order) {
        return new UpdateWrapper<WorkOrder>().eq("id", order.id).setSql("updated_at = CURRENT_TIMESTAMP");
    }

    private void event(WorkOrder order, long actorId, String action, String note) {
        OrderEvent event = new OrderEvent();
        event.orderId = order.id;
        event.actorId = actorId;
        event.action = action;
        event.status = order.status;
        event.note = note;
        events.insert(event);
    }

    private void notify(long userId, WorkOrder order, String message) {
        notifications.send(userId, "DISPATCH", order.id, "工单 #" + order.id + " · " + message);
    }

    private void notifyAdmins(WorkOrder order, String message) {
        users.selectList(new QueryWrapper<AppUser>().eq("role", "ADMIN").eq("enabled", true))
            .forEach(user -> notify(user.id, order, message));
    }

    private record Candidate(AppUser worker, long load, double rating) {}
}
