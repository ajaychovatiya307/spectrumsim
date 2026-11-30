package com.spectrumsim.service.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spectrumsim.config.CacheConfig;
import com.spectrumsim.dto.AuthenticatedUser;
import com.spectrumsim.dto.CoverageResponse;
import com.spectrumsim.entity.Role;
import com.spectrumsim.exception.ForbiddenException;
import com.spectrumsim.exception.ResourceNotFoundException;
import com.spectrumsim.service.ProjectService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

@ExtendWith(MockitoExtension.class)
class CoverageServiceTest {

    private static final AuthenticatedUser USER = new AuthenticatedUser(1L, "a@example.com", Role.USER);
    private static final CoverageResponse RESPONSE = new CoverageResponse(10L, null, List.of());

    @Mock
    private ProjectService projectService;
    @Mock
    private CoverageCalculator coverageCalculator;

    private ConcurrentMapCacheManager cacheManager;
    private CoverageService coverageService;

    @BeforeEach
    void setUp() {
        cacheManager = new ConcurrentMapCacheManager(CacheConfig.COVERAGE);
        coverageService = new CoverageService(projectService, coverageCalculator, cacheManager);
    }

    @Test
    void checksOwnershipBeforeCalculating() {
        when(coverageCalculator.calculate(10L)).thenReturn(RESPONSE);

        assertThat(coverageService.getCoverage(USER, 10L)).isSameAs(RESPONSE);

        InOrder order = inOrder(projectService, coverageCalculator);
        order.verify(projectService).getOwnedProject(USER, 10L);
        order.verify(coverageCalculator).calculate(10L);
    }

    @Test
    void anotherUsersProjectIsForbiddenEvenWhenTheResultIsCached() {
        cacheManager.getCache(CacheConfig.COVERAGE).put(10L, RESPONSE);
        when(projectService.getOwnedProject(USER, 10L)).thenThrow(new ForbiddenException("no"));

        assertThatThrownBy(() -> coverageService.getCoverage(USER, 10L)).isInstanceOf(ForbiddenException.class);
        verify(coverageCalculator, never()).calculate(any());
    }

    @Test
    void missingProjectIsNotFound() {
        when(projectService.getOwnedProject(USER, 99L)).thenThrow(ResourceNotFoundException.of("Project", 99L));

        assertThatThrownBy(() -> coverageService.getCoverage(USER, 99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(coverageCalculator, never()).calculate(any());
    }

    @Test
    void worksWhenTheCacheIsMissing() {
        CoverageService withoutCache = new CoverageService(projectService, coverageCalculator,
                mock(CacheManager.class));
        when(coverageCalculator.calculate(10L)).thenReturn(RESPONSE);

        assertThat(withoutCache.getCoverage(USER, 10L)).isSameAs(RESPONSE);
    }
}
