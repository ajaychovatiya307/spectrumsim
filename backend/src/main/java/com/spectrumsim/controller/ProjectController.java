package com.spectrumsim.controller;

import com.spectrumsim.config.OpenApiConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.ErrorResponse;
import com.spectrumsim.dto.PageResponse;
import com.spectrumsim.dto.ProjectRequest;
import com.spectrumsim.dto.ProjectResponse;
import com.spectrumsim.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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

/** Projects of the logged-in user. Every endpoint returns 403 for projects owned by someone else. */
@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Projects", description = "Planning projects (areas in which towers are placed)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME)
@ApiResponse(responseCode = "401", description = "Missing or invalid access token",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
public class ProjectController {

    static final Set<String> SORTABLE_FIELDS = Set.of("name", "createdAt", "updatedAt");

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    @Operation(summary = "List my projects (paginated)",
            description = "Query parameters: page (from 0), size (max 100), sort=name|createdAt|updatedAt[,asc|desc]")
    @ApiResponse(responseCode = "200", description = "One page of projects")
    @ApiResponse(responseCode = "400", description = "Unknown sort field",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public PageResponse<ProjectResponse> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Parameter(hidden = true)
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return projectService.list(user, SortWhitelist.check(pageable, SORTABLE_FIELDS));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of my projects")
    @ApiResponse(responseCode = "200", description = "The project")
    @ApiResponse(responseCode = "403", description = "Project belongs to another user",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Project not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ProjectResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return projectService.get(user, id);
    }

    @PostMapping
    @Operation(summary = "Create a project")
    @ApiResponse(responseCode = "201", description = "Project created")
    @ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal AuthenticatedUser user,
                                                  @Valid @RequestBody ProjectRequest request) {
        ProjectResponse created = projectService.create(user, request);
        return ResponseEntity.created(URI.create("/api/v1/projects/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update one of my projects")
    @ApiResponse(responseCode = "200", description = "Project updated")
    @ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "Project belongs to another user",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Project not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ProjectResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id,
                                  @Valid @RequestBody ProjectRequest request) {
        return projectService.update(user, id, request);
    }

    @PostMapping("/{id}/duplicate")
    @Operation(summary = "Copy a project and its towers as a new plan",
            description = "Creates \"<name> – Plan B\" (or the next free letter) with all towers copied, "
                    + "so alternatives can be compared without changing the original.")
    @ApiResponse(responseCode = "201", description = "The new project")
    @ApiResponse(responseCode = "403", description = "Project belongs to another user",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Project not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ProjectResponse> duplicate(@AuthenticationPrincipal AuthenticatedUser user,
                                                     @PathVariable Long id) {
        ProjectResponse copy = projectService.duplicate(user, id);
        return ResponseEntity.created(URI.create("/api/v1/projects/" + copy.id())).body(copy);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete one of my projects (and its towers)")
    @ApiResponse(responseCode = "204", description = "Project deleted")
    @ApiResponse(responseCode = "403", description = "Project belongs to another user",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Project not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        projectService.delete(user, id);
        return ResponseEntity.noContent().build();
    }
}
