package com.spectrumsim.service;

import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.PageResponse;
import com.spectrumsim.dto.ProjectRequest;
import com.spectrumsim.dto.ProjectResponse;
import com.spectrumsim.entity.Project;
import com.spectrumsim.exception.ForbiddenException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.mapper.ProjectMapper;
import com.spectrumsim.repository.ProjectRepository;
import com.spectrumsim.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Create, read, update and delete projects. A user can only see and change their own projects:
 * a project that exists but belongs to someone else gives 403, one that does not exist gives 404.
 */
@Slf4j
@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectMapper projectMapper;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository,
                          ProjectMapper projectMapper) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectMapper = projectMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> list(AuthenticatedUser user, Pageable pageable) {
        return PageResponse.from(projectRepository.findAllByOwnerId(user.id(), pageable), projectMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(AuthenticatedUser user, Long projectId) {
        return projectMapper.toResponse(getOwnedProject(user, projectId));
    }

    @Transactional
    public ProjectResponse create(AuthenticatedUser user, ProjectRequest request) {
        Project project = new Project(
                // A reference is enough to set the foreign key; no need to load the whole user
                userRepository.getReferenceById(user.id()),
                request.name().trim(), normalizeDescription(request.description()),
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        // saveAndFlush so the generated id and timestamps are in the response
        Project saved = projectRepository.saveAndFlush(project);
        log.info("User id={} created project id={}", user.id(), saved.getId());
        return projectMapper.toResponse(saved);
    }

    @Transactional
    public ProjectResponse update(AuthenticatedUser user, Long projectId, ProjectRequest request) {
        Project project = getOwnedProject(user, projectId);
        project.update(request.name().trim(), normalizeDescription(request.description()),
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        return projectMapper.toResponse(projectRepository.saveAndFlush(project));
    }

    @Transactional
    public void delete(AuthenticatedUser user, Long projectId) {
        projectRepository.delete(getOwnedProject(user, projectId));
        log.info("User id={} deleted project id={}", user.id(), projectId);
    }

    /**
     * Loads a project and checks that the user owns it. Also used by other services (e.g. towers),
     * so every project-scoped endpoint applies the same access rule.
     */
    @Transactional(readOnly = true)
    public Project getOwnedProject(AuthenticatedUser user, Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> ResourceNotFoundException.of("Project", projectId));
        if (!project.isOwnedBy(user.id())) {
            log.warn("User id={} tried to access project id={} owned by someone else", user.id(), projectId);
            throw new ForbiddenException("You do not have access to this project");
        }
        return project;
    }

    /** Blank descriptions are stored as null. */
    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
