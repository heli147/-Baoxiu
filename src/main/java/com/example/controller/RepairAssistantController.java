package com.example.controller;

import com.example.entity.WorkOrder.Category;
import com.example.security.AuthService;
import com.example.security.AuthService.Role;
import com.example.service.RepairAssistant;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/repair-assistant")
@SecurityRequirement(name = "token")
public class RepairAssistantController {
    private final AuthService auth;
    private final RepairAssistant assistant;

    public RepairAssistantController(AuthService auth, RepairAssistant assistant) {
        this.auth = auth;
        this.assistant = assistant;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RepairAssistant.Advice analyze(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam Category category, @RequestParam String description,
            @RequestParam(value = "photos", required = false) List<MultipartFile> photos) {
        if (auth.resolve(authorization).role() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅学生可以发起报修分析");
        }
        return assistant.analyze(category, description.strip(), photos == null ? List.of() : photos);
    }
}
