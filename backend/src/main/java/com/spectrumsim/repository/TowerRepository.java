package com.spectrumsim.repository;

import com.spectrumsim.entity.Tower;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TowerRepository extends JpaRepository<Tower, Long> {

    List<Tower> findAllByProjectIdOrderByIdAsc(Long projectId);

    /** A tower only counts as found when it belongs to the given project. */
    Optional<Tower> findByIdAndProjectId(Long id, Long projectId);

    long countByProjectId(Long projectId);

    /** Number of towers that would lie outside the given area (used before shrinking a project). */
    @Query("""
            select count(t) from Tower t
            where t.project.id = :projectId
              and (t.latitude < :minLat or t.latitude > :maxLat or t.longitude < :minLng or t.longitude > :maxLng)
            """)
    long countOutsideArea(@Param("projectId") Long projectId,
                          @Param("minLat") double minLat, @Param("minLng") double minLng,
                          @Param("maxLat") double maxLat, @Param("maxLng") double maxLng);

    /** Tower count per project for a whole page of projects in ONE query (avoids one query per project). */
    @Query("select t.project.id as projectId, count(t) as towerCount from Tower t "
            + "where t.project.id in :projectIds group by t.project.id")
    List<ProjectTowerCount> countByProjectIds(@Param("projectIds") Collection<Long> projectIds);

    interface ProjectTowerCount {
        Long getProjectId();

        long getTowerCount();
    }
}
