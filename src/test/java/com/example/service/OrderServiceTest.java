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

    final AuthService.Actor student101 = new AuthService.Actor(101, STUDENT, "学生 101");
    final AuthService.Actor worker201 = new AuthService.Actor(201, WORKER, "维修员 201");
    final AuthService.Actor worker202 = new AuthService.Actor(202, WORKER, "维修员 202");

    @BeforeEach
    void setUp() {
        service = new OrderService(mapper, eventMapper, reviewMapper, commentMapper,
            identity, notifications, userMapper, dispatch, skills);
    }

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

    @Test
    void claim_byStudent_isForbidden() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "当前角色无此操作权限"))
            .when(identity).require(student101, WORKER);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.claim(student101, 10L));

        assertEquals(403, ex.getStatusCode().value());
        verify(mapper, never()).update(isNull(), any());
    }

    @Test
    void progress_byOtherWorker_isForbidden() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, ASSIGNED, 201L));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.start(worker202, 10L, "到场"));

        assertEquals(403, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("只能更新本人负责的工单"));
        verify(mapper, never()).update(isNull(), any());
    }

    @Test
    void finish_beforeStart_returns409AndNoEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, ASSIGNED, 201L));
        when(mapper.update(isNull(), any())).thenReturn(0);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> service.finish(worker201, 10L, "直接完工"));

        assertEquals(409, ex.getStatusCode().value());
        verify(eventMapper, never()).insert(any(OrderEvent.class));
    }

    @Test
    void progress_success_writesStartEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, ASSIGNED, 201L));
        when(mapper.update(isNull(), any())).thenReturn(1);

        service.start(worker201, 10L, "  到场检查  ");

        ArgumentCaptor<OrderEvent> captor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(eventMapper).insert(captor.capture());
        assertEquals("START", captor.getValue().action);
        assertEquals(IN_PROGRESS, captor.getValue().status);
    }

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

    @Test
    void review_success_insertsReviewAndEvent() {
        when(mapper.selectById(10L)).thenReturn(order(10, 101, DONE, 201L));
        when(reviewMapper.insert(any(OrderReview.class))).thenAnswer(inv -> {
            OrderReview r = inv.getArgument(0);
            r.id = 1L;
            return 1;
        });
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

    @Test
    void workerRating_normalizesSingleWorker() {
        when(reviewMapper.aggregateForWorker(201)).thenReturn(new WorkerRatingStat(201, 3, 4.333));
        WorkerRating rating = service.workerRating(201);
        assertEquals(3, rating.reviewCount());
        assertEquals(4.3, rating.averageRating());
    }
}
