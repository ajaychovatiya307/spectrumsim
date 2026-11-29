package com.spectrumsim.controller;

import com.spectrumsim.config.OpenApiConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.ErrorResponse;
import com.spectrumsim.dto.TowerRequest;
import com.spectrumsim.dto.TowerResponse;
import com.spectrumsim.service.TowerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Towers of one of my projects. Project access rules apply: 403 for other users' projects. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/towers")
@Tag(name = "Towers", description = "Towers inside a project")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
@ApiResponse(responseCode = "401", description = "Missing or invalid access token",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(responseCode = "403", description = "Project belongs to another user",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(responseCode = "404", description = "Project or tower not found",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
public class TowerController {

    private final TowerService towerService;

    public TowerController(TowerService towerService) {
        this.towerService = towerService;
    }

    @GetMapping
    @Operation(summary = "List all towers of a project",
            description = "Not paginated: the map needs every tower, and a project holds at most "
                    + TowerService.MAX_TOWERS_PER_PROJECT + " towers.")
    @ApiResponse(responseCode = "200", description = "All towers, oldest first")
    public List<TowerResponse> list(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId) {
        return towerService.list(user, projectId);
    }

    @GetMapping("/{towerId}")
    @Operation(summary = "Get one tower")
    @ApiResponse(responseCode = "200", description = "The tower")
    public TowerResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId,
                             @PathVariable Long towerId) {
        return towerService.get(user, projectId, towerId);
    }

    @PostMapping
    @Operation(summary = "Add a tower (must be inside the project area)")
    @ApiResponse(responseCode = "201", description = "Tower created")
    @ApiResponse(responseCode = "400", description = "Invalid input, outside the project area, or tower limit reached",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<TowerResponse> create(@AuthenticationPrincipal AuthenticatedUser user,
                                                @PathVariable Long projectId,
                                                @Valid @RequestBody TowerRequest request) {
        TowerResponse created = towerService.create(user, projectId, request);
        return ResponseEntity.created(URI.create("/api/v1/projects/" + projectId + "/towers/" + created.id()))
                .body(created);
    }

    @PutMapping("/{towerId}")
    @Operation(summary = "Replace a tower's values (e.g. after moving it)")
    @ApiResponse(responseCode = "200", description = "Tower updated")
    @ApiResponse(responseCode = "400", description = "Invalid input or outside the project area",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public TowerResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId,
                                @PathVariable Long towerId, @Valid @RequestBody TowerRequest request) {
        return towerService.update(user, projectId, towerId, request);
    }

    @DeleteMapping("/{towerId}")
    @Operation(summary = "Delete a tower")
    @ApiResponse(responseCode = "204", description = "Tower deleted")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId,
                                       @PathVariable Long towerId) {
        towerService.delete(user, projectId, towerId);
        return ResponseEntity.noContent().build();
    }
}
