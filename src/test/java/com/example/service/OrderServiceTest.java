package com.example.service;

import com.example.dto.CreateReviewRequest;
import com.example.dto.WorkerRating;
import com.example.dto.WorkerRatingStat;
import com.example.entity.OrderEvent;
import com.example.entity.OrderReview;
import com.example.entity.WorkOrder;
import com.example.mapper.AppUserMapper;
import com.example.mapper.OrderCommentMapper;
import com.example.mapper.OrderEventMapper;
import com.example.mapper.OrderMapper;
import com.example.mapper.OrderReviewMapper;
import com.example.security.AuthService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import static com.example.entity.WorkOrder.Status.ASSIGNED;
import static com.example.entity.WorkOrder.Status.DONE;
import static com.example.entity.WorkOrder.Status.IN_PROGRESS;
import static com.example.entity.WorkOrder.Status.OPEN;
import static com.example.security.AuthService.Role.STUDENT;
import static com.example.security.AuthService.Role.WORKER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.HttpStatus;

/**
 * OrderService 单元测试：围绕工单状态机与权限规则。
 *
 * <p>用 Mockito 模拟所有 Mapper 与鉴权服务，不连 MySQL。重点验证四类规则：</p>
 * <ul>
 *   <li>抢单/开工/完工的合法状态流转，以及并发抢单时的 409 冲突；</li>
 *   <li>非负责人、非报修学生的越权操作一律 403；</li>
 *   <li>每次状态变更都要写入一条 OrderEvent 操作轨迹；</li>
 *   <li>维修员排行榜的排序规则：有评价优先、均分高优先、同分看评价数。</li>
 * </ul>
 *
 * <p>命名约定：{@code 被测方法_场景_预期结果}。</p>
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock OrderMapper mapper;
    @Mock OrderEventMapper eventMapper;
    @Mock OrderReviewMapper reviewMapper;
    @Mock OrderCommentMapper commentMapper;
    @Mock AuthService identity;
    @Mock NotificationService notifications;
    @Mock AppUserMapper userMapper;
    @Mock DispatchService dispatch;
    @Mock RepairSkills skills;

    OrderService service;

    // 固定三个操作人：一个学生 + 两个维修员，用于覆盖“本人/他人”的权限分支
    final AuthService.Actor student101 = new AuthService.Actor(101, STUDENT, "学生 101");
    final AuthService.Actor worker201 = new AuthService.Actor(201, WORKER, "维修员 201");
    final AuthService.Actor worker202 = new AuthService.Actor(202, WORKER, "维修员 202");

    /** 每个用例前重建 OrderService，确保依赖都是当前测试的 Mock 实例 */
    @BeforeEach
    void setUp() {
        service = new OrderService(mapper, eventMapper, reviewMapper, commentMapper,
            identity, notifications, userMapper, dispatch, skills);
    }

    /** 测试数据构造器：按参数拼一个工单，默认类别为水管、房间为 3 栋 502 */
    private WorkOrder order(long id, long studentId, WorkOrder.Status status, Long workerId) {
        WorkOrder o = new WorkOrder();
        o.id = id;
        o.studentId = studentId;
        o.category = WorkOrder.Category.PLUMBING;
        o.room = "3栋 502";
        o.description = "洗手盆漏水";
        o.status = status;
        o.workerId = workerId;
        return o;
    }

    /** 抢单成功：工单转为 ASSIGNED，并写入一条 actor 为 201 的 CLAIM 事件 */
    @Test
    void claim_success_updatesStatusAndWritesEvent() {
        WorkOrder open = order(10, 101, OPEN, null);
        when(mapper.selectById(10L)).thenReturn(open);
        when(mapper.update(isNull(), any())).thenReturn(1);

        service.claim(worker201, 10L);

        ArgumentCaptor<OrderEvent> captor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(eventMapper).insert(captor.capture());
        assertEquals("CLAIM", captor.getValue().action);
        assertEquals(ASSIGNED, captor.getValue().status);
        assertEquals(201, captor.getValue().actorId);
    }

    /**
     * 抢单冲突：更新返回 0 行说明已被别人抢先接单。
     *
     * <p>此时应抛 409，并且不写任何操作轨迹。</p>
     */
    @Test
    void claim_conflict_whenAlreadyTaken_returns409AndNoEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, OPEN, null));
        when(mapper.update(isNull(), any())).thenReturn(0);
        when(mapper.canHandle(202L, 10L)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.claim(worker202, 10L));

        assertEquals(409, ex.getStatusCode().value());
        verify(eventMapper, never()).insert(any(OrderEvent.class));
    }

    /** 越权抢单：学生调用维修员接口应 403，且不会触发任何更新 */
    @Test
    void claim_byStudent_isForbidden() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "当前角色无此操作权限"))
            .when(identity).require(student101, WORKER);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.claim(student101, 10L));

        assertEquals(403, ex.getStatusCode().value());
        verify(mapper, never()).update(isNull(), any());
    }

    /** 越权开工：维修员 202 去开工 201 负责的工单应 403，工单保持不变 */
    @Test
    void progress_byOtherWorker_isForbidden() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, ASSIGNED, 201L));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.start(worker202, 10L, "到场"));

        assertEquals(403, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("只能更新本人负责的工单"));
        verify(mapper, never()).update(isNull(), any());
    }

    /** 跳过开工直接完工：状态从 ASSIGNED 到 DONE 不被允许，返回 409 且不写事件 */
    @Test
    void finish_beforeStart_returns409AndNoEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, ASSIGNED, 201L));
        when(mapper.update(isNull(), any())).thenReturn(0);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.finish(worker201, 10L, "直接完工"));

        assertEquals(409, ex.getStatusCode().value());
        verify(eventMapper, never()).insert(any(OrderEvent.class));
    }

    /** 开工成功：状态转为 IN_PROGRESS，并记录一条 START 事件 */
    @Test
    void progress_success_writesStartEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, ASSIGNED, 201L));
        when(mapper.update(isNull(), any())).thenReturn(1);

        // 传入的说明带前后空格，Service 内部会 strip 后再存库
        service.start(worker201, 10L, "  到场检查  ");

        ArgumentCaptor<OrderEvent> captor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(eventMapper).insert(captor.capture());
        assertEquals("START", captor.getValue().action);
        assertEquals(IN_PROGRESS, captor.getValue().status);
    }

    /**
     * 评价的两道前置门槛：非 DONE 状态返回 409；非报修学生本人返回 403。
     */
    @Test
    void review_onlyAllowedForOwnerAndDone() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, IN_PROGRESS, 201L));

        ResponseStatusException notDone = assertThrows(ResponseStatusException.class,
            () -> service.review(student101, 10L, new CreateReviewRequest(5, "好")));
        assertEquals(409, notDone.getStatusCode().value());

        when(mapper.selectById(11L)).thenReturn(order(11, 102, DONE, 201L));
        ResponseStatusException notOwner = assertThrows(ResponseStatusException.class,
            () -> service.review(student101, 11L, new CreateReviewRequest(5, "好")));
        assertEquals(403, notOwner.getStatusCode().value());
    }

    /** 评价成功：插入评价记录后回查最新行，并写入一条操作事件 */
    @Test
    void review_success_insertsReviewAndEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, DONE, 201L));
        // 模拟插入回填主键 1
        when(reviewMapper.insert(any(OrderReview.class))).thenAnswer(inv -> {
            OrderReview r = inv.getArgument(0);
            r.id = 1L;
            return 1;
        });
        // 模拟插入后按 id 回查
        when(reviewMapper.selectById(1L)).thenAnswer(inv -> {
            OrderReview r = new OrderReview();
            r.id = 1L;
            r.orderId = 10L;
            r.studentId = 101L;
            r.rating = 5;
            r.comment = "很好";
            return r;
        });

        OrderReview saved = service.review(student101, 10L, new CreateReviewRequest(5, " 很好 "));

        assertEquals(1L, saved.id);
        verify(eventMapper).insert(any(OrderEvent.class));
    }

    /**
     * 维修员排行榜排序：204（5.0 分、3 条评价）→ 202（5.0 分、1 条）→ 201（4.25 分）→ 203（无评价）。
     */
    @Test
    void workerBoard_sortsByRatingThenReviewCountAndUnreviewedLast() {
        when(identity.workers()).thenReturn(List.of(worker201, worker202,
            new AuthService.Actor(203, WORKER, "维修员 203"),
            new AuthService.Actor(204, WORKER, "维修员 204")));
        when(reviewMapper.aggregateByWorker()).thenReturn(List.of(
            new WorkerRatingStat(201, 2, 4.25),
            new WorkerRatingStat(202, 1, 5.0),
            new WorkerRatingStat(204, 3, 5.0)
        ));

        List<WorkerRating> board = service.workerBoard(null);

        assertEquals(4, board.size());
        // 同为 5.0 分时，评价数多的 204 排在 202 前；有评价的排在无评价的 203 前。
        assertEquals(204, board.get(0).workerId());
        assertEquals(3, board.get(0).reviewCount());
        assertEquals(202, board.get(1).workerId());
        assertEquals(201, board.get(2).workerId());
        assertEquals(4.3, board.get(2).averageRating());
        assertEquals(203, board.get(3).workerId());
        assertEquals(0, board.get(3).reviewCount());
    }

    /** 单个维修员评分：平均分保留一位小数（4.333 → 4.3） */
    @Test
    void workerRating_normalizesSingleWorker() {
        when(reviewMapper.aggregateForWorker(201)).thenReturn(new WorkerRatingStat(201, 3, 4.333));
        WorkerRating rating = service.workerRating(201);
        assertEquals(3, rating.reviewCount());
        assertEquals(4.3, rating.averageRating());
    }
}
