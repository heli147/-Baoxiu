package com.example.dto;

import com.example.entity.WorkOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 50) @Schema(example = "李师傅") String displayName,
        @Size(max = 4) List<WorkOrder.Category> skills,
        @Size(max = 100) String skillNote) {}