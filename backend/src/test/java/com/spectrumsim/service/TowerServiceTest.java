package com.spectrumsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.TowerRequest;
import com.spectrumsim.dto.TowerResponse;
import com.spectrumsim.entity.Project;
import com.spectrumsim.entity.Role;
import com.spectrumsim.entity.Tower;
import com.spectrumsim.entity.TowerType;
import com.spectrumsim.entity.User;
import com.spectrumsim.exception.ForbiddenException;
import com.spectrumsim.exception.InvalidRequestException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.mapper.TowerMapper;
import com.spectrumsim.repository.NoBuildZoneRepository;
import com.spectrumsim.repository.TowerRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TowerServiceTest {

    private static final AuthenticatedUser OWNER = new AuthenticatedUser(1L, "owner@example.com", Role.USER);

    @Mock
    private TowerRepository towerRepository;
    @Mock
    private NoBuildZoneRepository zoneRepository;
    @Mock
    private ProjectService projectService;

    private TowerService towerService;
    private Project project; // area: lat 8.4..8.6, lng 76.8..77.0

    @BeforeEach
    void setUp() {
        towerService = new TowerService(towerRepository, zoneRepository, projectService, new TowerMapper());
        User owner = new User("Owner", "owner@example.com", "hash", Role.USER);
        ReflectionTestUtils.setField(owner, "id", 1L);
        project = new Project(owner, "P", null, 8.4, 76.8, 8.6, 77.0);
        ReflectionTestUtils.setField(project, "id", 10L);
    }

    private static TowerRequest request(double lat, double lng, TowerType type) {
        return new TowerRequest("  Tower A  ", lat, lng, type, null, null, null, null);
    }

    private void savesReturnTheTower() {
        when(towerRepository.saveAndFlush(any(Tower.class))).thenAnswer(inv -> {
            Tower tower = inv.getArgument(0);
            ReflectionTestUtils.setField(tower, "id", 100L);
            return tower;
        });
    }

    @Test
    void createFillsMissingValuesFromTheTowerTypeDefaults() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        savesReturnTheTower();

        TowerResponse response = towerService.create(OWNER, 10L, request(8.5, 76.9, TowerType.FIVE_G_MIDBAND));

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.projectId()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("Tower A");
        assertThat(response.frequencyMHz()).isEqualTo(3500);
        assertThat(response.transmitPowerDbm()).isEqualTo(43);
        assertThat(response.rangeKm()).isEqualTo(2.0);
        assertThat(response.cost()).isEqualByComparingTo("3500000");
    }

    @Test
    void createKeepsValuesTheClientProvided() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        savesReturnTheTower();

        TowerResponse response = towerService.create(OWNER, 10L, new TowerRequest("Custom", 8.5, 76.9,
                TowerType.FOUR_G_LTE, 2100.0, 40.0, 3.5, new BigDecimal("1999999.50")));

        assertThat(response.frequencyMHz()).isEqualTo(2100);
        assertThat(response.transmitPowerDbm()).isEqualTo(40);
        assertThat(response.rangeKm()).isEqualTo(3.5);
        assertThat(response.cost()).isEqualByComparingTo("1999999.50");
    }

    @Test
    void createOutsideTheProjectAreaIsRejected() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);

        assertThatThrownBy(() -> towerService.create(OWNER, 10L, request(9.0, 76.9, TowerType.FOUR_G_LTE)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageStartingWith("The tower must be inside the project area");
        verify(towerRepository, never()).saveAndFlush(any());
    }

    @Test
    void createIsRejectedWhenTheProjectIsFull() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        when(towerRepository.countByProjectId(10L)).thenReturn((long) TowerService.MAX_TOWERS_PER_PROJECT);

        assertThatThrownBy(() -> towerService.create(OWNER, 10L, request(8.5, 76.9, TowerType.FOUR_G_LTE)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("A project can have at most 500 towers");
    }

    @Test
    void accessRulesOfTheProjectApply() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenThrow(new ForbiddenException("no"));

        assertThatThrownBy(() -> towerService.list(OWNER, 10L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> towerService.create(OWNER, 10L, request(8.5, 76.9, TowerType.FOUR_G_LTE)))
                .isInstanceOf(ForbiddenException.class);
        verify(towerRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateMovesTheTowerAndReappliesDefaultsForTheNewType() {
        Tower tower = new Tower(project, new TowerMapper().toSpec(request(8.5, 76.9, TowerType.FOUR_G_LTE)));
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        when(towerRepository.findByIdAndProjectId(100L, 10L)).thenReturn(Optional.of(tower));
        when(towerRepository.saveAndFlush(tower)).thenReturn(tower);

        TowerResponse response = towerService.update(OWNER, 10L, 100L,
                request(8.55, 76.95, TowerType.FIVE_G_MMWAVE));

        assertThat(response.latitude()).isEqualTo(8.55);
        assertThat(response.longitude()).isEqualTo(76.95);
        assertThat(response.type()).isEqualTo(TowerType.FIVE_G_MMWAVE);
        assertThat(response.rangeKm()).isEqualTo(0.5);
    }

    @Test
    void movingATowerOutsideTheAreaIsRejected() {
        Tower tower = new Tower(project, new TowerMapper().toSpec(request(8.5, 76.9, TowerType.FOUR_G_LTE)));
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        when(towerRepository.findByIdAndProjectId(100L, 10L)).thenReturn(Optional.of(tower));

        assertThatThrownBy(() -> towerService.update(OWNER, 10L, 100L, request(8.5, 77.5, TowerType.FOUR_G_LTE)))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(tower.getLongitude()).isEqualTo(76.9);
    }

    @Test
    void towerOfAnotherProjectIsNotFound() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        when(towerRepository.findByIdAndProjectId(999L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> towerService.get(OWNER, 10L, 999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tower 999 not found");
        assertThatThrownBy(() -> towerService.delete(OWNER, 10L, 999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteRemovesTheTower() {
        Tower tower = new Tower(project, new TowerMapper().toSpec(request(8.5, 76.9, TowerType.FOUR_G_LTE)));
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        when(towerRepository.findByIdAndProjectId(100L, 10L)).thenReturn(Optional.of(tower));

        towerService.delete(OWNER, 10L, 100L);

        ArgumentCaptor<Tower> deleted = ArgumentCaptor.forClass(Tower.class);
        verify(towerRepository).delete(deleted.capture());
        assertThat(deleted.getValue()).isSameAs(tower);
    }

    @Test
    void listReturnsAllTowersOfTheProject() {
        when(projectService.getOwnedProject(OWNER, 10L)).thenReturn(project);
        when(towerRepository.findAllByProjectIdOrderByIdAsc(10L)).thenReturn(List.of(
                new Tower(project, new TowerMapper().toSpec(request(8.5, 76.9, TowerType.FOUR_G_LTE))),
                new Tower(project, new TowerMapper().toSpec(request(8.45, 76.85, TowerType.FIVE_G_MMWAVE)))));

        assertThat(towerService.list(OWNER, 10L)).extracting(TowerResponse::type)
                .containsExactly(TowerType.FOUR_G_LTE, TowerType.FIVE_G_MMWAVE);
    }
}
