package com.example.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProgressRequest(@NotBlank @Size(max = 200) String note) {}