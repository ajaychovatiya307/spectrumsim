package com.spectrumsim.service;

import com.spectrumsim.config.CacheConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.PageResponse;
import com.spectrumsim.dto.ProjectRequest;
import com.spectrumsim.dto.ProjectResponse;
import com.spectrumsim.entity.NoBuildZone;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.Tower;
import com.spectrumsim.entity.Tower.TowerSpec;
import com.spectrumsim.exception.ForbiddenException;
import com.spectrumsim.exception.InvalidRequestException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.mapper.ProjectMapper;
import com.spectrumsim.repository.NoBuildZoneRepository;
import com.spectrumsim.repository.ProjectRepository;
import com.spectrumsim.repository.TowerRepository;
import com.spectrumsim.repository.TowerRepository.ProjectTowerCount;
import com.spectrumsim.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Create, read, update and delete projects. A user can only see and change their own projects:
 * a project that exists but belongs to someone else gives 403, one that does not exist gives 404.
 * Updating or deleting a project evicts its cached coverage.
 */
@Slf4j
@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TowerRepository towerRepository;
    private final NoBuildZoneRepository zoneRepository;
    private final ProjectMapper projectMapper;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository,
                          TowerRepository towerRepository, NoBuildZoneRepository zoneRepository,
                          ProjectMapper projectMapper) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.towerRepository = towerRepository;
        this.zoneRepository = zoneRepository;
        this.projectMapper = projectMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> list(AuthenticatedUser user, Pageable pageable) {
        Page<Project> page = projectRepository.findAllByOwnerId(user.id(), pageable);
        // One extra query for the tower counts of the whole page, not one per project
        Map<Long, Long> towerCounts = page.isEmpty() ? Map.of()
                : towerRepository.countByProjectIds(page.map(Project::getId).getContent()).stream()
                        .collect(Collectors.toMap(ProjectTowerCount::getProjectId, ProjectTowerCount::getTowerCount));
        return PageResponse.from(page, project -> projectMapper.toResponse(project,
                towerCounts.getOrDefault(project.getId(), 0L)));
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(AuthenticatedUser user, Long projectId) {
        return withTowerCount(getOwnedProject(user, projectId));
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
        return projectMapper.toResponse(saved, 0);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.COVERAGE, key = "#projectId")
    public ProjectResponse update(AuthenticatedUser user, Long projectId, ProjectRequest request) {
        Project project = getOwnedProject(user, projectId);
        long towersOutside = towerRepository.countOutsideArea(projectId,
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        if (towersOutside > 0) {
            throw new InvalidRequestException(towersOutside + " tower(s) would be outside the new project area. "
                    + "Move or delete them first.");
        }
        long zonesOutside = zoneRepository.countOutsideArea(projectId,
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        if (zonesOutside > 0) {
            throw new InvalidRequestException(zonesOutside + " no-build zone(s) would stick out of the new project "
                    + "area. Resize or delete them first.");
        }
        project.update(request.name().trim(), normalizeDescription(request.description()),
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        return withTowerCount(projectRepository.saveAndFlush(project));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.COVERAGE, key = "#projectId")
    public void delete(AuthenticatedUser user, Long projectId) {
        projectRepository.delete(getOwnedProject(user, projectId));
        log.info("User id={} deleted project id={}", user.id(), projectId);
    }

    /**
     * Copies a project with all its towers and no-build zones into a new project of the same user, named "… – Plan B" (or the next
     * free letter), so a planner can try an alternative without touching the original.
     */
    @Transactional
    public ProjectResponse duplicate(AuthenticatedUser user, Long projectId) {
        Project original = getOwnedProject(user, projectId);
        Project copy = projectRepository.saveAndFlush(new Project(
                userRepository.getReferenceById(user.id()), nextPlanName(user.id(), original.getName()),
                original.getDescription(), original.getMinLat(), original.getMinLng(),
                original.getMaxLat(), original.getMaxLng()));

        List<Tower> towers = towerRepository.findAllByProjectIdOrderByIdAsc(projectId).stream()
                .map(tower -> new Tower(copy, new TowerSpec(tower.getName(), tower.getLatitude(),
                        tower.getLongitude(), tower.getType(), tower.getFrequencyMHz(),
                        tower.getTransmitPowerDbm(), tower.getRangeKm(), tower.getCost())))
                .toList();
        towerRepository.saveAll(towers);
        List<NoBuildZone> zones = zoneRepository.findAllByProjectIdOrderByIdAsc(projectId).stream()
                .map(zone -> new NoBuildZone(copy, zone.getName(), zone.getMinLat(), zone.getMinLng(),
                        zone.getMaxLat(), zone.getMaxLng()))
                .toList();
        zoneRepository.saveAll(zones);
        log.info("User id={} duplicated project id={} as id={} with {} towers and {} no-build zones", user.id(),
                projectId, copy.getId(), towers.size(), zones.size());
        return projectMapper.toResponse(copy, towers.size());
    }

    /** " – Plan B" style suffix at the end of a name. */
    private static final Pattern PLAN_SUFFIX = Pattern.compile("^(.*) – Plan ([A-Z])$");
    private static final int NAME_MAX_LENGTH = 100;

    /**
     * "Trivandrum" → "Trivandrum – Plan B"; if taken, Plan C, D …; duplicating "Trivandrum – Plan B" gives
     * "Trivandrum – Plan C" rather than "Trivandrum – Plan B – Plan B". Package-private for tests.
     */
    String nextPlanName(Long ownerId, String originalName) {
        Matcher matcher = PLAN_SUFFIX.matcher(originalName);
        String base = matcher.matches() ? matcher.group(1) : originalName;
        char first = matcher.matches() ? (char) (matcher.group(2).charAt(0) + 1) : 'B';
        for (char letter = first; letter <= 'Z'; letter++) {
            String candidate = withSuffix(base, " – Plan " + letter);
            if (!projectRepository.existsByOwnerIdAndName(ownerId, candidate)) {
                return candidate;
            }
        }
        // All letters used: fall back to numbered copies
        for (int number = 2; ; number++) {
            String candidate = withSuffix(base, " – copy " + number);
            if (!projectRepository.existsByOwnerIdAndName(ownerId, candidate)) {
                return candidate;
            }
        }
    }

    /** Appends a suffix, shortening the base so the result fits the 100-character name limit. */
    private static String withSuffix(String base, String suffix) {
        int room = NAME_MAX_LENGTH - suffix.length();
        return (base.length() > room ? base.substring(0, room).stripTrailing() : base) + suffix;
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

    private ProjectResponse withTowerCount(Project project) {
        return projectMapper.toResponse(project, towerRepository.countByProjectId(project.getId()));
    }

    /** Blank descriptions are stored as null. */
    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
