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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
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
    private final DispatchPolicy policy;
    private static final String CRITICAL_SINCE = "COALESCE(dispatch_started_at, created_at)";

    public DispatchService(OrderMapper orders, AppUserMapper users, OrderEventMapper events,
                           NotificationService notifications, AuthService auth, RepairSkills skills,
                           DispatchPolicy policy) {
        this.orders = orders;
        this.users = users;
        this.events = events;
        this.notifications = notifications;
        this.auth = auth;
        this.skills = skills;
        this.policy = policy;
    }

    // Called inside the order creation transaction, before the order is visible to other requests.
    public void initialize(WorkOrder order) {
        initialize(order, LocalDateTime.now(), policy.current());
    }

    private void initialize(WorkOrder order, LocalDateTime now, DispatchPolicy.Timing timing) {
        order.dispatchStartedAt = now;
        order.responseDueAt = now.plusSeconds(order.priority == CRITICAL
            ? timing.confirm(CRITICAL) : timing.pool(order.priority));
        orders.update(null, change(order).set("response_due_at", order.responseDueAt)
            .set("dispatch_started_at", now).set("next_dispatch_at", null));
        if (order.priority == CRITICAL) {
            alertOnce(order, "CRIT_NEW", "特急工单已进入调度，请关注处理进度");
        }
        if (missingSkill(order)) {
            waitForDispatch(order, MANUAL, null, "请确认具体维修技能");
        } else if (order.dispatchPaused) {
            waitForDispatch(order, PAUSED, null, null);
        } else if (order.priority == CRITICAL) {
            route(order, now, timing);
        } else if (order.priority == URGENT) {
            notifyAdmins(order, "紧急单已进入待接池，请关注抢单进度");
            dutyWorkers().stream().filter(worker -> orders.canHandle(worker.id, order.id))
                .forEach(worker -> notify(worker.id, order, "紧急工单已进入待接池，请在截止前响应"));
        }
    }

    public List<WorkOrder> dueOrders() {
        LocalDateTime now = LocalDateTime.now();
        return orders.selectList(new QueryWrapper<WorkOrder>()
            .and(q -> q.eq("status", OPEN).eq("dispatch_paused", false)
                .and(open -> open.isNull("dispatch_state").and(pool -> pool.eq("priority", CRITICAL)
                        .or().isNull("response_due_at").or().le("response_due_at", now))
                    .or().eq("dispatch_state", RETRY).le("next_dispatch_at", now)
                    .or().eq("dispatch_state", MANUAL).and(legacy ->
                        legacy.ne("category", WorkOrder.Category.OTHER).or().isNotNull("skill_id")))
                .or().eq("status", ASSIGNED).eq("dispatch_state", OFFERED)
                    .and(offer -> offer.isNull("offer_due_at").or().le("offer_due_at", now)))
            .last("ORDER BY FIELD(priority,'CRITICAL','URGENT','NORMAL'), updated_at, id LIMIT 100"));
    }

    @Transactional
    public void processDue(long id) {
        WorkOrder order = locked(id);
        LocalDateTime now = LocalDateTime.now();
        if (order.status == OPEN && !order.dispatchPaused) {
            if (order.dispatchState == RETRY && reached(order.nextDispatchAt, now)
                || order.dispatchState == MANUAL && !missingSkill(order)) {
                route(order, now, policy.current());
            } else if (order.dispatchState == null) {
                DispatchPolicy.Timing timing = policy.current();
                if (order.responseDueAt == null && order.priority != CRITICAL) {
                    // Backfill the deadline for old orders using their original creation time.
                    order.responseDueAt = order.createdAt.plusSeconds(timing.pool(order.priority));
                    orders.update(null, change(order).set("response_due_at", order.responseDueAt));
                }
                if (order.priority == CRITICAL || reached(order.responseDueAt, now)) {
                    if (order.priority != CRITICAL) {
                        event(order, 0, "POOL_LATE", "抢单窗口结束，系统开始自动派单");
                    }
                    route(order, now, timing, order.priority == CRITICAL ? null : "抢单超时");
                }
            }
        } else if (order.status == ASSIGNED && order.dispatchState == OFFERED && reached(order.offerDueAt, now)) {
            event(order, order.workerId, "OFFER_LATE", "派单确认超时，系统已收回");
            notify(order.workerId, order, "确认超时，系统已收回派单");
            route(order, now, policy.current(), order.priority == CRITICAL ? null : "派单确认超时");
        }
    }

    public List<WorkOrder> dueAlerts() {
        LocalDateTime now = LocalDateTime.now();
        return orders.selectList(new QueryWrapper<WorkOrder>().eq("priority", CRITICAL).and(q ->
            q.and(wait -> wait.isNull("responded_at").and(status -> status.eq("status", OPEN)
                    .or().eq("status", ASSIGNED).eq("dispatch_state", OFFERED))
                .and(level -> level.apply(CRITICAL_SINCE + " <= {0}", now.minusSeconds(policy.criticalWarn))
                        .apply(missingAlert("CRIT_WARN"))
                    .or().apply(CRITICAL_SINCE + " <= {0}", now.minusSeconds(policy.criticalEscalate))
                        .apply(missingAlert("CRIT_ESC"))))
            .or().eq("status", ASSIGNED).isNull("dispatch_state")
                .le("responded_at", now.minusSeconds(policy.criticalArrival)).apply(missingAlert("ARRIVAL_LATE")))
            .orderByAsc("id").last("LIMIT 100"));
    }

    @Transactional
    public void processAlerts(long id) {
        WorkOrder order = locked(id);
        if (order.priority != CRITICAL) return;
        LocalDateTime now = LocalDateTime.now();
        if (order.respondedAt == null && (order.status == OPEN || order.dispatchState == OFFERED)) {
            LocalDateTime since = order.dispatchStartedAt == null ? order.createdAt : order.dispatchStartedAt;
            if (!since.plusSeconds(policy.criticalWarn).isAfter(now)) {
                alertOnce(order, "CRIT_WARN", "特急工单仍未确认接单，请关注调度进度");
            }
            if (!since.plusSeconds(policy.criticalEscalate).isAfter(now)) {
                alertOnce(order, "CRIT_ESC", "特急工单仍无人响应，请联系宿管或校内应急人员协调");
            }
        } else if (order.status == ASSIGNED && order.dispatchState == null && order.respondedAt != null
            && !order.respondedAt.plusSeconds(policy.criticalArrival).isAfter(now)) {
            alertOnce(order, "ARRIVAL_LATE", "特急工单超过到场目标，尚未记录开工，请核实到场情况");
        }
    }

    private static boolean reached(LocalDateTime due, LocalDateTime now) {
        return due == null || !due.isAfter(now);
    }

    private String missingAlert(String action) {
        return "NOT EXISTS (SELECT 1 FROM order_event e WHERE e.order_id=work_order.id AND e.action='" + action + "')";
    }

    private void alertOnce(WorkOrder order, String action, String message) {
        if (events.selectCount(new QueryWrapper<OrderEvent>().eq("order_id", order.id).eq("action", action)) > 0) return;
        event(order, 0, action, message);
        notifyAdmins(order, message);
        if ("CRIT_ESC".equals(action) || "ARRIVAL_LATE".equals(action)) {
            notify(order.studentId, order, message);
        }
    }

    @Transactional
    public WorkOrder respond(AuthService.Actor actor, long id, boolean accept, String reason, LocalDateTime expectedDue) {
        auth.require(actor, WORKER);
        WorkOrder order = locked(id);
        if (order.status != ASSIGNED || order.dispatchState != OFFERED || !Long.valueOf(actor.id()).equals(order.workerId)) {
            throw new ResponseStatusException(CONFLICT, "此派单已变化，请刷新任务");
        }
        LocalDateTime now = LocalDateTime.now();
        if (reached(order.offerDueAt, now)) throw new ResponseStatusException(CONFLICT, "派单已超时");
        if (expectedDue != null && !expectedDue.equals(order.offerDueAt)) {
            throw new ResponseStatusException(CONFLICT, "派单已更新，请刷新后重新确认");
        }
        if (accept) {
            int changed = orders.update(null, change(order).apply(OrderMapper.MATCH, actor.id())
                .set("dispatch_state", null).set("offer_due_at", null).set("dispatch_paused", false).set("responded_at", now));
            if (changed == 0) throw new ResponseStatusException(BAD_REQUEST, "你的技能已变更，请拒绝此派单以便重新安排");
            event(order, actor.id(), "OFFER_ACCEPT", "维修员确认接单");
            notify(order.studentId, order, "维修员已确认接单");
        } else {
            if (reason == null || reason.isBlank() || reason.length() > 160) {
                throw new ResponseStatusException(BAD_REQUEST, "请填写 1 至 160 字的无法处理原因");
            }
            event(order, actor.id(), "OFFER_REJECT", reason.strip());
            route(order, now, policy.current());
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
        if (order.dispatchState == OFFERED && Long.valueOf(workerId).equals(order.workerId)
            && !reached(order.offerDueAt, LocalDateTime.now())) {
            return order;
        }
        if (!offer(order, worker, LocalDateTime.now(), policy.current(), null)) {
            throw new ResponseStatusException(BAD_REQUEST, "该维修员的技能与工单不匹配");
        }
        event(order, actor.id(), "MANUAL_PICK", "管理员指派维修员 #" + workerId);
        return orders.selectById(id);
    }

    @Transactional
    public WorkOrder control(AuthService.Actor actor, long id, Control command) {
        auth.require(actor, ADMIN);
        WorkOrder order = locked(id);
        if (order.status != OPEN && order.dispatchState != OFFERED) {
            throw new ResponseStatusException(CONFLICT, "工单已处理，无法调整自动调度");
        }
        if (command == Control.PAUSE) {
            if (order.dispatchPaused) return order;
            if (order.workerId != null) notify(order.workerId, order, "管理员已暂停自动调度并收回派单");
            order.dispatchPaused = true;
            orders.update(null, change(order).set("dispatch_paused", true));
            waitForDispatch(order, PAUSED, null, null);
            event(order, actor.id(), "AUTO_PAUSE", "管理员暂停自动调度");
        } else {
            if (order.dispatchState == OFFERED) {
                throw new ResponseStatusException(CONFLICT, "当前派单正在等待确认");
            }
            if (order.dispatchPaused && command != Control.RESUME) {
                throw new ResponseStatusException(CONFLICT, "请先恢复自动调度");
            }
            if (missingSkill(order)) {
                throw new ResponseStatusException(BAD_REQUEST, "请先确认具体维修技能");
            }
            if (command == Control.RESUME && !order.dispatchPaused) return order;
            order.dispatchPaused = false;
            orders.update(null, change(order).set("dispatch_paused", false));
            event(order, actor.id(), command == Control.RESUME ? "AUTO_RESUME" : "AUTO_RETRY",
                command == Control.RESUME ? "管理员恢复自动调度" : "管理员触发即时匹配");
            route(order, LocalDateTime.now(), policy.current());
        }
        notify(order.studentId, order, command == Control.PAUSE ? "管理员正在协调维修人员" : "系统已重新检查可用维修员");
        return orders.selectById(id);
    }

    public enum Control { RETRY, PAUSE, RESUME }

    public Map<String, Object> guidance() {
        return Map.of("emergencyPhone", policy.emergencyPhone, "criticalArrivalSeconds", policy.criticalArrival);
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
            .set("offer_due_at", null).set("dispatch_state", null).set("next_dispatch_at", null));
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
                skills.names(user.id), orders.averageRating(user.id), orderId == null ? null : score(user, LocalDateTime.now()).score()))
            .toList();
    }

    public record WorkerAvailability(long id, String displayName, String username,
                                     boolean onDuty, long activeLoad, List<String> skills,
                                     List<String> otherSkills, double averageRating, Double dispatchScore) {}

    private void route(WorkOrder order, LocalDateTime now, DispatchPolicy.Timing timing) {
        route(order, now, timing, null);
    }

    private void route(WorkOrder order, LocalDateTime now, DispatchPolicy.Timing timing, String timeout) {
        if (order.dispatchPaused) {
            if (timeout != null) notifyAdmins(order, timeout + "，自动调度已暂停，请手动协调", true);
            waitForDispatch(order, PAUSED, null, null);
            return;
        }
        if (missingSkill(order)) {
            waitForDispatch(order, MANUAL, null, "请确认具体维修技能");
            return;
        }
        int retry = timing.retry(order.priority);
        LocalDateTime coolingSince = now.minusSeconds(Math.max(timing.confirm(order.priority), 2L * retry));
        List<Candidate> candidates = dutyWorkers().stream()
            .filter(worker -> !worker.id.equals(order.workerId))
            .filter(worker -> orders.canHandle(worker.id, order.id))
            .filter(worker -> !orders.recentlyOffered(order.id, worker.id, coolingSince))
            .map(worker -> score(worker, now))
            .sorted(Comparator.comparingDouble(Candidate::score).reversed()
                .thenComparingLong(candidate -> candidate.worker().id))
            .toList();
        for (Candidate candidate : candidates) {
            if (offer(order, candidate.worker(), now, timing, candidate)) {
                if (timeout != null) notifyAdmins(order, timeout + "，已发出新派单，等待维修员确认", true);
                return;
            }
        }
        // 将超时和本轮重试合并为一条通知，后续空轮询只推进重试时间。
        String reason = timeout == null ? "" : timeout + "，";
        waitForDispatch(order, RETRY, now.plusSeconds(retry),
            reason + "暂无可立即派单的值班维修员，系统将继续匹配", timeout != null);
    }

    private boolean missingSkill(WorkOrder order) {
        return order.category == WorkOrder.Category.OTHER && order.skillId == null;
    }

    private void waitForDispatch(WorkOrder order, WorkOrder.DispatchState state, LocalDateTime next, String message) {
        waitForDispatch(order, state, next, message, false);
    }

    private void waitForDispatch(WorkOrder order, WorkOrder.DispatchState state, LocalDateTime next,
                                 String message, boolean timedOut) {
        boolean firstWait = order.dispatchState != state;
        orders.update(null, change(order).set("status", OPEN).set("worker_id", null)
            .set("dispatch_state", state).set("offer_due_at", null).set("next_dispatch_at", next));
        order.status = OPEN;
        order.dispatchState = state;
        order.workerId = null;
        if (firstWait && message != null) {
            event(order, 0, state.name(), message);
            notifyAdmins(order, message, timedOut);
            notify(order.studentId, order, message);
        }
    }

    private boolean offer(WorkOrder order, AppUser worker, LocalDateTime now, DispatchPolicy.Timing timing, Candidate candidate) {
        Long previous = order.workerId;
        boolean automatic = candidate != null;
        int changed = orders.update(null, change(order).apply(OrderMapper.MATCH, worker.id)
            .apply("EXISTS (SELECT 1 FROM app_user WHERE id={0} AND role='WORKER' AND enabled"
                + (automatic ? " AND on_duty" : "") + ")", worker.id)
            .set("status", ASSIGNED).set("worker_id", worker.id)
            .set("dispatch_state", OFFERED).set("next_dispatch_at", null)
            .set("offer_due_at", now.plusSeconds(timing.confirm(order.priority)).truncatedTo(ChronoUnit.MICROS)));
        if (changed == 0) return false;
        order.status = ASSIGNED;
        event(order, worker.id, automatic ? "DISPATCH" : "MANUAL_OFFER",
            automatic ? candidate.explanation() : "管理员向技能匹配的维修员发出派单");
        notify(worker.id, order, "收到派单，请在截止前确认或填写拒绝原因");
        notify(order.studentId, order, "已发出派单，等待维修员确认");
        if (previous != null && !previous.equals(worker.id) && !automatic) {
            notify(previous, order, "管理员已将派单转给其他维修员");
        }
        return true;
    }

    private Candidate score(AppUser worker, LocalDateTime now) {
        double load = 35.0 / (1 + orders.activeLoad(worker.id));
        double rating = orders.averageRating(worker.id);
        double evaluation = 25 * (rating > 0 ? rating / 5 : 0.6);
        Double seconds = orders.averageResponseSeconds(worker.id);
        double speed = 20 * (seconds == null ? 0.6 : 1 / (1 + Math.max(0, seconds) / 120));
        Double onTime = orders.onTimeRate(worker.id, policy.criticalArrival);
        double completion = 15 * (onTime == null ? 0.6 : onTime);
        LocalDateTime lastOffer = orders.lastOffer(worker.id);
        double fairness = 5 * (lastOffer == null ? 1 : Math.min(1, Math.max(0, Duration.between(lastOffer, now).toSeconds()) / 3600.0));
        return new Candidate(worker, load, evaluation, speed, completion, fairness);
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
        notifyAdmins(order, message, false);
    }

    private void notifyAdmins(WorkOrder order, String message, boolean timedOut) {
        String type = "DISPATCH";
        String label = "";
        if (order.priority == URGENT) {
            type = "URGENT_FOCUS";
            label = "紧急单重点提醒";
        } else if (order.priority == NORMAL && timedOut) {
            type = "NORMAL_TIMEOUT";
            label = "普通单超时提醒";
        }
        String content = (label.isEmpty() ? "" : "【" + label + "】") + "工单 #" + order.id + " · " + message;
        for (AppUser admin : users.selectList(new QueryWrapper<AppUser>().eq("role", "ADMIN").eq("enabled", true))) {
            notifications.send(admin.id, type, order.id, content);
        }
    }

    private record Candidate(AppUser worker, double load, double rating, double speed, double completion, double fairness) {
        double score() {
            return load + rating + speed + completion + fairness;
        }

        String explanation() {
            return String.format(Locale.ROOT, "技能匹配且在值班，综合 %.1f 分（负载 %.1f/35，评价 %.1f/25，响应 %.1f/20，达标率 %.1f/15，派单间隔 %.1f/5）",
                score(), load, rating, speed, completion, fairness);
        }
    }
}
