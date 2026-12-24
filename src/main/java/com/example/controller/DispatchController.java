package com.example.controller;

import com.example.entity.WorkOrder;
import com.example.security.AuthService;
import com.example.service.DispatchService;
import com.example.service.DispatchPolicy;
import java.time.LocalDateTime;

import static com.example.security.AuthService.Role.ADMIN;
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

    private final DispatchPolicy policy;
    private final AuthService auth;

    public DispatchController(DispatchService dispatch, DispatchPolicy policy, AuthService auth) {
        this.dispatch = dispatch;
        this.policy = policy;
        this.auth = auth;
    }

    public record DutyRequest(@NotNull Boolean onDuty) {}
    public record ResponseRequest(@NotNull Boolean accept, @Size(max = 160) String reason, LocalDateTime offerDueAt) {}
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
        return dispatch.respond(actor, id, input.accept(), input.reason(), input.offerDueAt());
    }

    @PutMapping("/admin/orders/{id}/priority")
    WorkOrder priority(AuthService.Actor actor, @PathVariable("id") long id, @Valid @RequestBody PriorityRequest input) {
        return dispatch.changePriority(actor, id, input.priority(), input.reason());
    }

    @PutMapping("/admin/orders/{id}/skill")
    WorkOrder skill(AuthService.Actor actor, @PathVariable("id") long id, @Valid @RequestBody SkillRequest input) {
        return dispatch.changeSkill(actor, id, input.skillId());
    }

    public record ControlRequest(@NotNull DispatchService.Control command) {}

    @PostMapping("/admin/dispatch/orders/{id}/control")
    WorkOrder control(AuthService.Actor actor, @PathVariable("id") long id, @Valid @RequestBody ControlRequest input) {
        return dispatch.control(actor, id, input.command());
    }

    @GetMapping("/admin/dispatch/settings")
    DispatchPolicy.Timing settings(AuthService.Actor actor) {
        auth.require(actor, ADMIN);
        return policy.current();
    }

    @PutMapping("/admin/dispatch/settings")
    DispatchPolicy.Timing saveSettings(AuthService.Actor actor, @Valid @RequestBody DispatchPolicy.Timing timing) {
        auth.require(actor, ADMIN);
        return policy.save(timing);
    }

    @GetMapping("/dispatch/guidance")
    Map<String, Object> guidance(AuthService.Actor actor) {
        if (actor == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED);
        return dispatch.guidance();
    }

    @GetMapping("/admin/dispatch/workers")
    List<DispatchService.WorkerAvailability> roster(AuthService.Actor actor, @RequestParam(name = "orderId", required = false) Long orderId) {
        return dispatch.roster(actor, orderId);
    }
}
