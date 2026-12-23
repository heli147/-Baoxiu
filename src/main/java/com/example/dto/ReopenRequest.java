package com.example.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ReopenRequest(@Size(max = 200) @Schema(example = "水龙头还是有点渗水，麻烦再检查一下") String note) {}