package com.spectrumsim.mapper;

import com.spectrumsim.dto.ProjectResponse;
import com.spectrumsim.entity.Project;
import org.springframework.stereotype.Component;

/** Converts {@link Project} entities to API responses. */
@Component
public class ProjectMapper {

    public ProjectResponse toResponse(Project project, long towerCount) {
        return new ProjectResponse(project.getId(), project.getName(), project.getDescription(),
                project.getMinLat(), project.getMinLng(), project.getMaxLat(), project.getMaxLng(), towerCount,
                project.getCreatedAt(), project.getUpdatedAt());
    }
}
