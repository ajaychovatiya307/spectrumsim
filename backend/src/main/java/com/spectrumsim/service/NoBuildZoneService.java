package com.spectrumsim.service;

import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.NoBuildZoneRequest;
import com.spectrumsim.dto.NoBuildZoneResponse;
import com.spectrumsim.entity.NoBuildZone;
import com.spectrumsim.entity.Project;
import com.spectrumsim.exception.InvalidRequestException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.repository.NoBuildZoneRepository;
import com.spectrumsim.repository.TowerRepository;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * No-build zones of a project: rectangles where towers must not stand (sea, lakes, reserves, airports, ...).
 * Rules: a zone lies inside the project area, a project has at most {@value #MAX_ZONES_PER_PROJECT} zones,
 * and a zone can never contain a tower (neither when the zone is drawn nor when a tower is placed).
 * Access follows the project: only its owner may read or change its zones.
 */
@Slf4j
@Service
public class NoBuildZoneService {

    public static final int MAX_ZONES_PER_PROJECT = 50;

    private final NoBuildZoneRepository zoneRepository;
    private final TowerRepository towerRepository;
    private final ProjectService projectService;

    public NoBuildZoneService(NoBuildZoneRepository zoneRepository, TowerRepository towerRepository,
                              ProjectService projectService) {
        this.zoneRepository = zoneRepository;
        this.towerRepository = towerRepository;
        this.projectService = projectService;
    }

    @Transactional(readOnly = true)
    public List<NoBuildZoneResponse> list(AuthenticatedUser user, Long projectId) {
        projectService.getOwnedProject(user, projectId);
        return zoneRepository.findAllByProjectIdOrderByIdAsc(projectId).stream().map(NoBuildZoneResponse::from).toList();
    }

    @Transactional
    public NoBuildZoneResponse create(AuthenticatedUser user, Long projectId, NoBuildZoneRequest request) {
        Project project = projectService.getOwnedProject(user, projectId);
        if (zoneRepository.countByProjectId(projectId) >= MAX_ZONES_PER_PROJECT) {
            throw new InvalidRequestException("A project can have at most " + MAX_ZONES_PER_PROJECT
                    + " no-build zones");
        }
        validate(project, request);
        NoBuildZone saved = zoneRepository.saveAndFlush(new NoBuildZone(project, request.name().trim(),
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng()));
        log.info("User id={} added no-build zone id={} to project id={}", user.id(), saved.getId(), projectId);
        return NoBuildZoneResponse.from(saved);
    }

    /** Full replace: rename and/or resize. */
    @Transactional
    public NoBuildZoneResponse update(AuthenticatedUser user, Long projectId, Long zoneId, NoBuildZoneRequest request) {
        Project project = projectService.getOwnedProject(user, projectId);
        NoBuildZone zone = findInProject(zoneId, projectId);
        validate(project, request);
        zone.update(request.name().trim(), request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        return NoBuildZoneResponse.from(zoneRepository.saveAndFlush(zone));
    }

    @Transactional
    public void delete(AuthenticatedUser user, Long projectId, Long zoneId) {
        projectService.getOwnedProject(user, projectId);
        zoneRepository.delete(findInProject(zoneId, projectId));
        log.info("User id={} deleted no-build zone id={} from project id={}", user.id(), zoneId, projectId);
    }

    /**
     * The zone containing the point, if any. Used by tower placement: a tower inside a zone is rejected.
     * Must be called inside a transaction that already checked project access.
     */
    @Transactional(readOnly = true)
    public Optional<NoBuildZone> zoneContaining(Long projectId, double latitude, double longitude) {
        return zoneRepository.findAllByProjectIdOrderByIdAsc(projectId).stream()
                .filter(zone -> zone.contains(latitude, longitude))
                .findFirst();
    }

    private void validate(Project project, NoBuildZoneRequest request) {
        boolean inside = request.minLat() >= project.getMinLat() && request.maxLat() <= project.getMaxLat()
                && request.minLng() >= project.getMinLng() && request.maxLng() <= project.getMaxLng();
        if (!inside) {
            throw new InvalidRequestException("The no-build zone must lie inside the project area");
        }
        long towersInside = towerRepository.countInsideArea(project.getId(),
                request.minLat(), request.minLng(), request.maxLat(), request.maxLng());
        if (towersInside > 0) {
            throw new InvalidRequestException(towersInside + " tower(s) stand inside this no-build zone. "
                    + "Move or delete them first.");
        }
    }

    /** A zone id from another project is reported as "not found". */
    private NoBuildZone findInProject(Long zoneId, Long projectId) {
        return zoneRepository.findByIdAndProjectId(zoneId, projectId)
                .orElseThrow(() -> ResourceNotFoundException.of("No-build zone", zoneId));
    }
}
