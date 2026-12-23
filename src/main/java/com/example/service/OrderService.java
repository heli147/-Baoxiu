package com.example.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.dto.CreateOrderRequest;
import com.example.entity.OrderEvent;
import com.example.entity.WorkOrder;
import com.example.mapper.OrderEventMapper;
import com.example.mapper.OrderMapper;
import com.example.security.DemoIdentity;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static com.example.entity.WorkOrder.Status.*;
import static com.example.security.DemoIdentity.Role.*;
import static org.springframework.http.HttpStatus.*;

// 调用关系：OrderController → OrderService → OrderMapper / OrderEventMapper → MySQL(work_order / order_event)
//
// 状态机（每次成功操作都会在同一个事务里更新 work_order 并追加一条 order_event）：
//   提交：新工单 → OPEN           （学生，CREATE，说明“提交报修”）
//   抢单：OPEN → ASSIGNED         （维修员，CLAIM，说明“维修员 + 编号”）
//   开工：ASSIGNED → IN_PROGRESS  （当前负责人，START，说明为请求里的 note）
//   完工：IN_PROGRESS → DONE      （当前负责人，FINISH，说明为请求里的 note）
//
// 并发与事务说明（对应实验提交要求）：
// 1. 抢单和进度更新都用 UpdateWrapper 把“要匹配的条件”和“要更新的值”拼成同一条 UPDATE：
//      抢单：WHERE id = ? AND status = 'OPEN' SET status='ASSIGNED', worker_id=?, updated_at=CURRENT_TIMESTAMP()
//      开工：WHERE id = ? AND worker_id = ? AND status = 'ASSIGNED' SET status='IN_PROGRESS', ...
//      完工：WHERE id = ? AND worker_id = ? AND status = 'IN_PROGRESS' SET status='DONE', ...
//    检查状态、抢占修改在数据库的一次原子更新里完成，而不是“先查状态再无条件改”，避免两个请求之间被插入修改。
// 2. 两名维修员同时抢同一张 OPEN 工单时，InnoDB 对同一行的 UPDATE 会加行锁并串行执行：
//    第一条 SQL 满足条件，影响行数 rows = 1，成功把 status 改为 ASSIGNED；第二条 SQL 拿到锁执行时
//    status 已是 ASSIGNED，不再满足 status='OPEN'，影响行数 rows = 0，Service 据此抛出 409，数据库只产生一个胜者。
// 3. claim / progress 方法标注 @Transactional：先改 work_order，再 log(...) 写 order_event，两次写入共享同一事务。
//    如果条件更新失败（rows != 1），在写事件之前就抛异常，不会追加历史；
//    如果更新成功但事件插入失败，异常未被吞掉，Spring 回滚整个事务，work_order 恢复到原状态，也不会留下孤立历史。
// 4. “失败不追加历史”：所有失败路径（403 角色/归属不符、404 不存在、409 状态已变化、400 参数校验）
//    都在 log(...) 之前抛出，因此 order_event 不会有新增记录。
@Service
public class OrderService {
    private final OrderMapper mapper;
    private final OrderEventMapper eventMapper;
    private final DemoIdentity identity;

    // 构造方法注入 OrderEventMapper，成员命名为 eventMapper（实验二任务 2）
    public OrderService(OrderMapper mapper, OrderEventMapper eventMapper, DemoIdentity identity) {
        this.mapper = mapper;
        this.eventMapper = eventMapper;
        this.identity = identity;
    }

    @Transactional
    public WorkOrder create(DemoIdentity.Actor actor, CreateOrderRequest input) {
        identity.require(actor, STUDENT);
        WorkOrder order = new WorkOrder();
        order.studentId = actor.id();
        order.category = input.category();
        order.room = input.room().strip();
        order.description = input.description().strip();
        mapper.insert(order);
        // 插入工单取得自增 ID 后，在同一个事务里追加 CREATE 事件
        log(order.id, actor.id(), "CREATE", OPEN, "提交报修");
        return find(order.id);
    }

    public List<WorkOrder> mine(DemoIdentity.Actor actor) {
        identity.require(actor, STUDENT);
        return mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("student_id", actor.id())
            .orderByDesc("id"));
    }

    // 待接池：只允许维修员查看，仅查询状态为 OPEN 的工单，按工单 id 升序排列
    public List<WorkOrder> available(DemoIdentity.Actor actor) {
        identity.require(actor, WORKER);
        return mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("status", OPEN)
            .orderByAsc("id"));
    }

    // 本人任务：只允许维修员查看，按当前身份编号筛选 worker_id，按工单 id 降序排列
    public List<WorkOrder> tasks(DemoIdentity.Actor actor) {
        identity.require(actor, WORKER);
        return mapper.selectList(new QueryWrapper<WorkOrder>()
            .eq("worker_id", actor.id())
            .orderByDesc("id"));
    }

    // 抢单：@Transactional 把“条件更新 work_order”和“追加 CLAIM 历史”放进同一个事务
    @Transactional
    public WorkOrder claim(DemoIdentity.Actor actor, long id) {
        identity.require(actor, WORKER);
        find(id); // 工单不存在时在这里直接返回 404
        // 关键：UpdateWrapper 把 id 与“原状态必须是 OPEN”作为同一 WHERE 条件，
        // 只有仍处于 OPEN 的工单才会被改成 ASSIGNED，并写入当前维修员编号。
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("status", OPEN)
            .set("status", ASSIGNED)
            .set("worker_id", actor.id())
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            // 没有匹配到 OPEN 工单（已被别人抢先或被撤销）：409，不写 CLAIM 历史
            throw new ResponseStatusException(CONFLICT, "工单状态已变化");
        }
        log(id, actor.id(), "CLAIM", ASSIGNED, "维修员 " + actor.id());
        return find(id);
    }

    // 开工/完工共用进度更新方法：
    //   to = IN_PROGRESS 时要求原状态 ASSIGNED，记录 START；
    //   to = DONE 时要求原状态 IN_PROGRESS，记录 FINISH。
    // @Transactional 保证 work_order 更新和 order_event 插入同时成功或同时回滚。
    @Transactional
    public WorkOrder progress(DemoIdentity.Actor actor, long id, WorkOrder.Status to, String note) {
        identity.require(actor, WORKER);
        WorkOrder order = find(id); // 不存在 → 404
        // 只有当前负责人才能更新进度：未分配或负责人不是自己 → 403，不写历史
        if (order.workerId == null || order.workerId.longValue() != actor.id()) {
            throw new ResponseStatusException(FORBIDDEN, "只能更新本人负责的工单");
        }
        WorkOrder.Status from = to == IN_PROGRESS ? ASSIGNED : IN_PROGRESS;
        // 条件更新同时限制 id、负责人、原状态，防止越权或跳过中间状态
        int rows = mapper.update(null, new UpdateWrapper<WorkOrder>()
            .eq("id", id)
            .eq("worker_id", actor.id())
            .eq("status", from)
            .set("status", to)
            .setSql("updated_at = CURRENT_TIMESTAMP"));
        if (rows != 1) {
            // 状态不符合流转顺序（如 ASSIGNED 直接完工、已完成再次完工）→ 409，不写历史
            throw new ResponseStatusException(CONFLICT, "工单状态已变化");
        }
        log(id, actor.id(), to == IN_PROGRESS ? "START" : "FINISH", to, note);
        return find(id);
    }

    // 历史查询：只允许报修学生本人或当前负责人查看；按事件 id 升序返回
    public List<OrderEvent> history(DemoIdentity.Actor actor, long id) {
        WorkOrder order = find(id); // 不存在 → 404
        boolean allowed = switch (actor.role()) {
            case STUDENT -> order.studentId == actor.id();
            case WORKER -> order.workerId != null && order.workerId == actor.id();
            case ADMIN -> false;
        };
        if (!allowed) throw new ResponseStatusException(FORBIDDEN, "无权查看该工单的记录");
        return eventMapper.selectList(new QueryWrapper<OrderEvent>()
            .eq("order_id", id)
            .orderByAsc("id"));
    }

    // 统一记录历史：四种业务操作都复用此方法，向 order_event 插入一条事件。
    // 注意：调用本方法前业务条件必须已经校验/更新成功；本方法只负责追加事件。
    private void log(long orderId, long actorId, String action, WorkOrder.Status status, String note) {
        OrderEvent event = new OrderEvent();
        event.orderId = orderId;
        event.actorId = actorId;
        event.action = action;
        event.status = status;
        event.note = note;
        eventMapper.insert(event);
    }

    private WorkOrder find(long id) {
        WorkOrder order = mapper.selectById(id);
        if (order == null) throw new ResponseStatusException(NOT_FOUND, "工单不存在");
        return order;
    }

}