package com.example.controller;

import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.DispatchService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api")
public class DispatchController {
    private final DispatchService dispatch;

    public DispatchController(DispatchService dispatch) {
        this.dispatch = dispatch;
    }

    public record DutyRequest(@NotNull Boolean onDuty) {}
    public record ResponseRequest(@NotNull Boolean accept, @Size(max = 160) String reason) {}
    public record SkillRequest(@NotNull Long skillId) {}
    public record PriorityRequest(@NotNull WorkOrder.Priority priority, @Size(max = 160) String reason) {}

    @GetMapping("/workers/me/duty")
    Map<String, Boolean> duty(AuthService.Actor actor) {
        return dispatch.duty(actor, null);
    }

    @PutMapping("/workers/me/duty")
    Map<String, Boolean> setDuty(AuthService.Actor actor, @Valid @RequestBody DutyRequest input) {
        return dispatch.duty(actor, input.onDuty());
    }

    @PostMapping("/orders/{id}/dispatch-response")
    WorkOrder respond(AuthService.Actor actor, @PathVariable("id") long id, @Valid @RequestBody ResponseRequest input) {
        return dispatch.respond(actor, id, input.accept(), input.reason());
    }

    @PutMapping("/admin/orders/{id}/priority")
    WorkOrder priority(AuthService.Actor actor, @PathVariable("id") long id, @Valid @RequestBody PriorityRequest input) {
        return dispatch.changePriority(actor, id, input.priority(), input.reason());
    }

    @PutMapping("/admin/orders/{id}/skill")
    WorkOrder skill(AuthService.Actor actor, @PathVariable("id") long id, @Valid @RequestBody SkillRequest input) {
        return dispatch.changeSkill(actor, id, input.skillId());
    }

    @GetMapping("/admin/dispatch/workers")
    List<DispatchService.WorkerAvailability> roster(AuthService.Actor actor, @RequestParam(name = "orderId", required = false) Long orderId) {
        return dispatch.roster(actor, orderId);
    }
}
