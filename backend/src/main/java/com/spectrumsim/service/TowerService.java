package com.spectrumsim.service;

import com.spectrumsim.config.CacheConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.TowerRequest;
import com.spectrumsim.dto.TowerResponse;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.Tower;
import com.spectrumsim.entity.Tower.TowerSpec;
import com.spectrumsim.exception.InvalidRequestException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.mapper.TowerMapper;
import com.spectrumsim.repository.NoBuildZoneRepository;
import com.spectrumsim.repository.TowerRepository;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Towers of a project. Access follows the project: only its owner may read or change its towers.
 * Towers must lie inside the project area and outside its no-build zones.
 * Every change evicts the project's cached coverage, so the next coverage request recalculates it.
 */
@Slf4j
@Service
public class TowerService {

    /**
     * Upper limit per project. The map loads all towers of a project at once (no pagination), and the
     * coverage engine evaluates every tower for every grid cell, so the number must stay bounded.
     */
    public static final int MAX_TOWERS_PER_PROJECT = 500;

    private final TowerRepository towerRepository;
    private final NoBuildZoneRepository zoneRepository;
    private final ProjectService projectService;
    private final TowerMapper towerMapper;

    public TowerService(TowerRepository towerRepository, NoBuildZoneRepository zoneRepository,
                        ProjectService projectService, TowerMapper towerMapper) {
        this.towerRepository = towerRepository;
        this.zoneRepository = zoneRepository;
        this.projectService = projectService;
        this.towerMapper = towerMapper;
    }

    @Transactional(readOnly = true)
    public List<TowerResponse> list(AuthenticatedUser user, Long projectId) {
        projectService.getOwnedProject(user, projectId);
        return towerRepository.findAllByProjectIdOrderByIdAsc(projectId).stream().map(towerMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TowerResponse get(AuthenticatedUser user, Long projectId, Long towerId) {
        projectService.getOwnedProject(user, projectId);
        return towerMapper.toResponse(findInProject(towerId, projectId));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.COVERAGE, key = "#projectId")
    public TowerResponse create(AuthenticatedUser user, Long projectId, TowerRequest request) {
        Project project = projectService.getOwnedProject(user, projectId);
        if (towerRepository.countByProjectId(projectId) >= MAX_TOWERS_PER_PROJECT) {
            throw new InvalidRequestException("A project can have at most " + MAX_TOWERS_PER_PROJECT + " towers");
        }
        TowerSpec spec = towerMapper.toSpec(request);
        requireInsideProject(project, spec);
        requireOutsideNoBuildZones(projectId, spec);
        Tower saved = towerRepository.saveAndFlush(new Tower(project, spec));
        log.info("User id={} added tower id={} to project id={}", user.id(), saved.getId(), projectId);
        return towerMapper.toResponse(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.COVERAGE, key = "#projectId")
    public TowerResponse update(AuthenticatedUser user, Long projectId, Long towerId, TowerRequest request) {
        Project project = projectService.getOwnedProject(user, projectId);
        Tower tower = findInProject(towerId, projectId);
        TowerSpec spec = towerMapper.toSpec(request);
        requireInsideProject(project, spec);
        requireOutsideNoBuildZones(projectId, spec);
        tower.apply(spec);
        return towerMapper.toResponse(towerRepository.saveAndFlush(tower));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.COVERAGE, key = "#projectId")
    public void delete(AuthenticatedUser user, Long projectId, Long towerId) {
        projectService.getOwnedProject(user, projectId);
        towerRepository.delete(findInProject(towerId, projectId));
        log.info("User id={} deleted tower id={} from project id={}", user.id(), towerId, projectId);
    }

    /** A tower id from another project is reported as "not found", never as someone else's tower. */
    private Tower findInProject(Long towerId, Long projectId) {
        return towerRepository.findByIdAndProjectId(towerId, projectId)
                .orElseThrow(() -> ResourceNotFoundException.of("Tower", towerId));
    }

    private void requireOutsideNoBuildZones(Long projectId, TowerSpec spec) {
        zoneRepository.findAllByProjectIdOrderByIdAsc(projectId).stream()
                .filter(zone -> zone.contains(spec.latitude(), spec.longitude()))
                .findFirst()
                .ifPresent(zone -> {
                    throw new InvalidRequestException("The tower is inside the no-build zone \"" + zone.getName()
                            + "\". Choose a location outside it.");
                });
    }

    private static void requireInsideProject(Project project, TowerSpec spec) {
        if (!project.contains(spec.latitude(), spec.longitude())) {
            throw new InvalidRequestException("The tower must be inside the project area (latitude "
                    + project.getMinLat() + " to " + project.getMaxLat() + ", longitude "
                    + project.getMinLng() + " to " + project.getMaxLng() + ")");
        }
    }
}
