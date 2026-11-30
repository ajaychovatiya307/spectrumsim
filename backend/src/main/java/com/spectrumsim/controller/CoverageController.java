package com.spectrumsim.controller;

import com.spectrumsim.config.OpenApiConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.CoverageResponse;
import com.spectrumsim.dto.ErrorResponse;
import com.spectrumsim.service.coverage.CoverageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Signal coverage of a project, calculated from its towers. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/coverage")
@Tag(name = "Coverage", description = "Signal coverage analysis")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class CoverageController {

    private final CoverageService coverageService;

    public CoverageController(CoverageService coverageService) {
        this.coverageService = coverageService;
    }

    @GetMapping
    @Operation(summary = "Coverage grid and summary of a project",
            description = "Splits the project area into cells and classifies each as STRONG, WEAK or NONE. "
                    + "Results are cached until a tower or the project changes.")
    @ApiResponse(responseCode = "200", description = "Summary and all grid cells")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "Project belongs to another user",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Project not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public CoverageResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId) {
        return coverageService.getCoverage(user, projectId);
    }
}
