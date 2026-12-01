package com.spectrumsim.controller;

import com.spectrumsim.config.OpenApiConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.ErrorResponse;
import com.spectrumsim.dto.NoBuildZoneRequest;
import com.spectrumsim.dto.NoBuildZoneResponse;
import com.spectrumsim.service.NoBuildZoneService;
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

/** No-build zones of one of my projects. Project access rules apply: 403 for other users' projects. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/no-build-zones")
@Tag(name = "No-build zones", description = "Areas where towers must not be placed (sea, reserves, ...)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
@ApiResponse(responseCode = "401", description = "Missing or invalid access token",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(responseCode = "403", description = "Project belongs to another user",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(responseCode = "404", description = "Project or zone not found",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
public class NoBuildZoneController {

    private final NoBuildZoneService zoneService;

    public NoBuildZoneController(NoBuildZoneService zoneService) {
        this.zoneService = zoneService;
    }

    @GetMapping
    @Operation(summary = "List the no-build zones of a project",
            description = "Not paginated: the map needs all of them, and a project has at most "
                    + NoBuildZoneService.MAX_ZONES_PER_PROJECT + ".")
    @ApiResponse(responseCode = "200", description = "All zones, oldest first")
    public List<NoBuildZoneResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                          @PathVariable Long projectId) {
        return zoneService.list(user, projectId);
    }

    @PostMapping
    @Operation(summary = "Add a no-build zone (inside the project area, not over existing towers)")
    @ApiResponse(responseCode = "201", description = "Zone created")
    @ApiResponse(responseCode = "400", description = "Invalid input, outside the project, over towers, or limit reached",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<NoBuildZoneResponse> create(@AuthenticationPrincipal AuthenticatedUser user,
                                                      @PathVariable Long projectId,
                                                      @Valid @RequestBody NoBuildZoneRequest request) {
        NoBuildZoneResponse created = zoneService.create(user, projectId, request);
        return ResponseEntity.created(
                URI.create("/api/v1/projects/" + projectId + "/no-build-zones/" + created.id())).body(created);
    }

    @PutMapping("/{zoneId}")
    @Operation(summary = "Rename or resize a no-build zone")
    @ApiResponse(responseCode = "200", description = "Zone updated")
    @ApiResponse(responseCode = "400", description = "Invalid input, outside the project, or over towers",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public NoBuildZoneResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId,
                                      @PathVariable Long zoneId, @Valid @RequestBody NoBuildZoneRequest request) {
        return zoneService.update(user, projectId, zoneId, request);
    }

    @DeleteMapping("/{zoneId}")
    @Operation(summary = "Delete a no-build zone")
    @ApiResponse(responseCode = "204", description = "Zone deleted")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long projectId,
                                       @PathVariable Long zoneId) {
        zoneService.delete(user, projectId, zoneId);
        return ResponseEntity.noContent().build();
    }
}
