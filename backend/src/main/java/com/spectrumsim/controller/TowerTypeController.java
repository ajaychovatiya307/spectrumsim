package com.spectrumsim.controller;

import com.spectrumsim.config.OpenApiConfig;
import com.spectrumsim.dto.TowerTypeResponse;
import com.spectrumsim.entity.TowerType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The available tower types and their default values, so the frontend does not hard-code them. */
@RestController
@RequestMapping("/api/v1/tower-types")
@Tag(name = "Towers")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class TowerTypeController {

    private static final List<TowerTypeResponse> TYPES =
            Arrays.stream(TowerType.values()).map(TowerTypeResponse::from).toList();

    @GetMapping
    @Operation(summary = "List tower types with their default frequency, power, range and cost")
    public List<TowerTypeResponse> list() {
        return TYPES;
    }
}
