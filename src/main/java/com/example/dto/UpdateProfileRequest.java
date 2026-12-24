package com.example.dto;

import com.example.entity.WorkOrder.Category;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 50) @Schema(example = "李师傅") String displayName,
        @Size(max = 4) List<@NotNull Category> skills,
        @Size(max = 310) String skillNote) {}