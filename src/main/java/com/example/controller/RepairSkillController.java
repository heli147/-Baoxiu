package com.example.controller;

import com.example.security.AuthService;
import com.example.service.RepairSkills;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static com.example.security.AuthService.Role.ADMIN;

@RestController
@RequestMapping("/api")
public class RepairSkillController {
    private final RepairSkills skills;
    private final AuthService auth;

    public RepairSkillController(RepairSkills skills, AuthService auth) {
        this.skills = skills;
        this.auth = auth;
    }

    public record SkillInput(@NotBlank @Size(max = 30) String name,
                             @Size(max = 10) List<@NotBlank @Size(max = 30) String> aliases) {
        List<String> terms() { return aliases == null ? List.of() : aliases; }
    }
    public record MemberInput(@NotNull Boolean member) {}

    @GetMapping("/repair-skills")
    List<RepairSkills.Skill> list() {
        return skills.list();
    }

    @GetMapping("/workers/me/skills")
    Map<String, Object> workerSkills(AuthService.Actor actor) {
        auth.require(actor, AuthService.Role.WORKER);
        return Map.of("skills", auth.skillsOf(actor.id()), "otherSkills", skills.names(actor.id()));
    }

    @GetMapping("/admin/repair-skills")
    Map<String, Object> listAdmin(AuthService.Actor actor) {
        auth.require(actor, ADMIN);
        return Map.of("skills", skills.entries(), "workers", skills.workers());
    }

    @PostMapping("/admin/repair-skills")
    RepairSkills.Skill create(AuthService.Actor actor, @Valid @RequestBody SkillInput input) {
        auth.require(actor, ADMIN);
        return skills.create(input.name(), input.terms());
    }

    @PutMapping("/admin/repair-skills/{id}")
    RepairSkills.Skill update(AuthService.Actor actor, @PathVariable("id") long id,
                              @Valid @RequestBody SkillInput input) {
        auth.require(actor, ADMIN);
        return skills.update(id, input.name(), input.terms());
    }

    @PutMapping("/admin/repair-skills/{id}/workers/{workerId}")
    Map<String, Boolean> member(AuthService.Actor actor, @PathVariable("id") long id,
                                @PathVariable("workerId") long workerId, @Valid @RequestBody MemberInput input) {
        auth.require(actor, ADMIN);
        skills.setMember(id, workerId, input.member());
        return Map.of("member", input.member());
    }
}
