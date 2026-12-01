package com.spectrumsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.PageResponse;
import com.spectrumsim.dto.ProjectRequest;
import com.spectrumsim.dto.ProjectResponse;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.Role;
import com.spectrumsim.entity.User;
import com.spectrumsim.exception.ForbiddenException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.mapper.ProjectMapper;
import com.spectrumsim.exception.InvalidRequestException;
import com.spectrumsim.repository.NoBuildZoneRepository;
import com.spectrumsim.repository.ProjectRepository;
import com.spectrumsim.repository.TowerRepository;
import com.spectrumsim.repository.TowerRepository.ProjectTowerCount;
import com.spectrumsim.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final AuthenticatedUser OWNER = new AuthenticatedUser(1L, "owner@example.com", Role.USER);
    private static final AuthenticatedUser OTHER = new AuthenticatedUser(2L, "other@example.com", Role.USER);
    private static final ProjectRequest REQUEST =
            new ProjectRequest("  Trivandrum  ", "  City centre ", 8.45, 76.88, 8.58, 77.02);

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TowerRepository towerRepository;
    @Mock
    private NoBuildZoneRepository zoneRepository;

    private ProjectService projectService;

    @BeforeEach
    void setUp() {
        projectService = new ProjectService(projectRepository, userRepository, towerRepository, zoneRepository, new ProjectMapper());
    }

    private static User user(long id) {
        User user = new User("User " + id, "user" + id + "@example.com", "hash", Role.USER);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static Project project(long id, long ownerId) {
        Project project = new Project(user(ownerId), "Project " + id, null, 8.4, 76.8, 8.6, 77.0);
        ReflectionTestUtils.setField(project, "id", id);
        return project;
    }

    @Test
    void createTrimsInputAndAssignsTheCurrentUserAsOwner() {
        when(userRepository.getReferenceById(1L)).thenReturn(user(1));
        when(projectRepository.saveAndFlush(any(Project.class))).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 10L);
            return p;
        });

        ProjectResponse response = projectService.create(OWNER, REQUEST);

        ArgumentCaptor<Project> saved = ArgumentCaptor.forClass(Project.class);
        verify(projectRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().isOwnedBy(1L)).isTrue();
        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("Trivandrum");
        assertThat(response.description()).isEqualTo("City centre");
        assertThat(response.maxLng()).isEqualTo(77.02);
    }

    @Test
    void blankDescriptionIsStoredAsNull() {
        when(userRepository.getReferenceById(1L)).thenReturn(user(1));
        when(projectRepository.saveAndFlush(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectResponse response = projectService.create(OWNER,
                new ProjectRequest("P", "   ", 8.45, 76.88, 8.58, 77.02));

        assertThat(response.description()).isNull();
    }

    @Test
    void listReturnsOnlyTheUsersProjectsAsAPage() {
        Pageable pageable = PageRequest.of(0, 20);
        when(projectRepository.findAllByOwnerId(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(project(10, 1), project(11, 1)), pageable, 2));
        when(towerRepository.countByProjectIds(List.of(10L, 11L))).thenReturn(List.of(towerCount(10L, 3)));

        PageResponse<ProjectResponse> page = projectService.list(OWNER, pageable);

        assertThat(page.content()).extracting(ProjectResponse::id).containsExactly(10L, 11L);
        // Project 11 has no towers, so it is missing from the grouped count query
        assertThat(page.content()).extracting(ProjectResponse::towerCount).containsExactly(3L, 0L);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void getReturnsOwnProject() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project(10, 1)));

        assertThat(projectService.get(OWNER, 10L).name()).isEqualTo("Project 10");
    }

    @Test
    void getOfAnotherUsersProjectIsForbidden() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project(10, 1)));

        assertThatThrownBy(() -> projectService.get(OTHER, 10L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void getOfMissingProjectIsNotFound() {
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.get(OWNER, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Project 99 not found");
    }

    @Test
    void updateChangesNameAndArea() {
        Project existing = project(10, 1);
        when(projectRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(projectRepository.saveAndFlush(existing)).thenReturn(existing);

        ProjectResponse response = projectService.update(OWNER, 10L, REQUEST);

        assertThat(response.name()).isEqualTo("Trivandrum");
        assertThat(response.minLat()).isEqualTo(8.45);
    }

    @Test
    void updateIsRejectedWhenTowersWouldEndUpOutsideTheArea() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project(10, 1)));
        when(towerRepository.countOutsideArea(10L, 8.45, 76.88, 8.58, 77.02)).thenReturn(2L);

        assertThatThrownBy(() -> projectService.update(OWNER, 10L, REQUEST))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageStartingWith("2 tower(s) would be outside the new project area");
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateOfAnotherUsersProjectIsForbiddenAndChangesNothing() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project(10, 1)));

        assertThatThrownBy(() -> projectService.update(OTHER, 10L, REQUEST)).isInstanceOf(ForbiddenException.class);
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteRemovesOwnProject() {
        Project existing = project(10, 1);
        when(projectRepository.findById(10L)).thenReturn(Optional.of(existing));

        projectService.delete(OWNER, 10L);

        verify(projectRepository).delete(existing);
    }

    @Test
    void deleteOfAnotherUsersProjectIsForbidden() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project(10, 1)));

        assertThatThrownBy(() -> projectService.delete(OTHER, 10L)).isInstanceOf(ForbiddenException.class);
        verify(projectRepository, never()).delete(any());
    }

    @Test
    void firstCopyIsPlanB() {
        assertThat(projectService.nextPlanName(1L, "Trivandrum")).isEqualTo("Trivandrum – Plan B");
    }

    @Test
    void takenLettersAreSkipped() {
        when(projectRepository.existsByOwnerIdAndName(1L, "Trivandrum – Plan B")).thenReturn(true);
        when(projectRepository.existsByOwnerIdAndName(1L, "Trivandrum – Plan C")).thenReturn(true);

        assertThat(projectService.nextPlanName(1L, "Trivandrum")).isEqualTo("Trivandrum – Plan D");
    }

    @Test
    void copyingAPlanContinuesTheLettersInsteadOfStackingSuffixes() {
        assertThat(projectService.nextPlanName(1L, "Trivandrum – Plan B")).isEqualTo("Trivandrum – Plan C");
    }

    @Test
    void longNamesAreShortenedToFitTheLimit() {
        String name = projectService.nextPlanName(1L, "x".repeat(100));

        assertThat(name).hasSize(100).endsWith(" – Plan B");
    }

    @Test
    void afterPlanZNumberedCopiesAreUsed() {
        when(projectRepository.existsByOwnerIdAndName(eq(1L), matches(".* – Plan [B-Z]"))).thenReturn(true);

        assertThat(projectService.nextPlanName(1L, "Trivandrum")).isEqualTo("Trivandrum – copy 2");
    }

    @Test
    void duplicateOfAnotherUsersProjectIsForbidden() {
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project(10, 1)));

        assertThatThrownBy(() -> projectService.duplicate(OTHER, 10L)).isInstanceOf(ForbiddenException.class);
        verify(projectRepository, never()).saveAndFlush(any());
    }

    private static ProjectTowerCount towerCount(Long projectId, long count) {
        return new ProjectTowerCount() {
            @Override
            public Long getProjectId() {
                return projectId;
            }

            @Override
            public long getTowerCount() {
                return count;
            }
        };
    }

    @Test
    void containsIncludesTheEdges() {
        Project project = project(10, 1); // 8.4..8.6, 76.8..77.0

        assertThat(project.contains(8.5, 76.9)).isTrue();
        assertThat(project.contains(8.4, 76.8)).isTrue();
        assertThat(project.contains(8.6, 77.0)).isTrue();
        assertThat(project.contains(8.39, 76.9)).isFalse();
        assertThat(project.contains(8.5, 77.01)).isFalse();
    }
}
