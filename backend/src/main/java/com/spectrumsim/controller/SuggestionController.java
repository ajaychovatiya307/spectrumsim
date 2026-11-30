package com.spectrumsim.controller;

import com.spectrumsim.config.OpenApiConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.ErrorResponse;
import com.spectrumsim.dto.SuggestionResponse;
import com.spectrumsim.service.coverage.SuggestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tower suggestions for a project. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/suggest")
@Tag(name = "Coverage")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
public class SuggestionController {

    private final SuggestionService suggestionService;

    public SuggestionController(SuggestionService suggestionService) {
        this.suggestionService = suggestionService;
    }

    /**
     * POST because it runs a calculation on demand (not a cacheable lookup); it does not create anything.
     */
    @PostMapping
    @Operation(summary = "Suggest the next tower",
            description = "Finds the largest dead zone and proposes the tower that covers the most of it per "
                    + "rupee. Nothing is created: accept the proposal by posting its 'tower' to the tower API.")
    @ApiResponse(responseCode = "200", description = "A proposal, or found=false with the reason")
    @ApiResponse(responseCode = "400", description = "The project already has the maximum number of towers",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "Project belongs to another user",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Project not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public SuggestionResponse suggest(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId) {
        return suggestionService.suggest(user, projectId);
    }
}
