package com.spectrumsim.repository;

import com.spectrumsim.entity.NoBuildZone;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoBuildZoneRepository extends JpaRepository<NoBuildZone, Long> {

    List<NoBuildZone> findAllByProjectIdOrderByIdAsc(Long projectId);

    /** A zone only counts as found when it belongs to the given project. */
    Optional<NoBuildZone> findByIdAndProjectId(Long id, Long projectId);

    long countByProjectId(Long projectId);

    /** Zones that would stick out of the given area (checked before shrinking a project). */
    @Query("""
            select count(z) from NoBuildZone z
            where z.project.id = :projectId
              and (z.minLat < :minLat or z.maxLat > :maxLat or z.minLng < :minLng or z.maxLng > :maxLng)
            """)
    long countOutsideArea(@Param("projectId") Long projectId,
                          @Param("minLat") double minLat, @Param("minLng") double minLng,
                          @Param("maxLat") double maxLat, @Param("maxLng") double maxLng);
}
