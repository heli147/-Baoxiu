package com.example.controller;

import com.example.entity.WorkOrder.Category;
import com.example.security.AuthService;
import com.example.security.AuthService.Role;
import com.example.service.RepairAssistant;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * AI 报修助手接口：根据报修类别、文字描述与现场照片生成故障分析建议。
 *
 * <p>仅学生角色可以调用，避免维修员或管理员误用教学演示功能。</p>
 */
@RestController
@RequestMapping("/api/repair-assistant")
@SecurityRequirement(name = "token")
public class RepairAssistantController {
    private final RepairAssistant assistant;

    /** 注入报修助手服务 */
    public RepairAssistantController(RepairAssistant assistant) {
        this.assistant = assistant;
    }

    /**
     * 分析报修内容并返回故障分析与排查建议。
     *
     * @param actor 当前登录用户
     * @param category 报修类别
     * @param description 故障描述文字
     * @param photos 现场照片（可选）
     * @return 结构化的分析建议
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RepairAssistant.Advice analyze(
            @Parameter(hidden = true) AuthService.Actor actor,
            @RequestParam Category category, @RequestParam String description,
            @RequestParam(value = "photos", required = false) List<MultipartFile> photos) {
        if (actor.role() != Role.STUDENT) {
            // 角色不符时直接返回 403
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅学生可以发起报修分析");
        }
        // photos 允许缺省，转成空列表交给服务层统一处理
        return assistant.analyze(category, description.strip(), photos == null ? List.of() : photos);
    }
}
