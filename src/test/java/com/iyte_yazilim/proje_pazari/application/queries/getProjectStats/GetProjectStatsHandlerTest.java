package com.iyte_yazilim.proje_pazari.application.queries.getProjectStats;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.ProjectStatsDTO;
import com.iyte_yazilim.proje_pazari.domain.enums.ProjectStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectApplicationRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetProjectStatsHandlerTest {

    @Mock private ProjectRepository projectRepository;

    @Mock private ProjectApplicationRepository applicationRepository;

    @InjectMocks private GetProjectStatsHandler handler;

    @Test
    @DisplayName("Should aggregate projects by status and category with average applications")
    void shouldAggregateProjectsByStatusAndCategory() {
        when(projectRepository.countByStatus(ProjectStatus.DRAFT)).thenReturn(1L);
        when(projectRepository.countByStatus(ProjectStatus.OPEN)).thenReturn(10L);
        when(projectRepository.countByStatus(ProjectStatus.IN_PROGRESS)).thenReturn(5L);
        when(projectRepository.countByStatus(ProjectStatus.COMPLETED)).thenReturn(3L);
        when(projectRepository.countByStatus(ProjectStatus.CANCELLED)).thenReturn(2L);
        when(projectRepository.findAll())
                .thenReturn(
                        List.of(
                                projectWithCategory("AI"),
                                projectWithCategory("AI"),
                                projectWithCategory(null)));
        when(projectRepository.count()).thenReturn(3L);
        when(applicationRepository.count()).thenReturn(12L);

        ApiResponse<ProjectStatsDTO> response = handler.handle(new GetProjectStatsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Project statistics retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(3L, response.getData().getTotalProjects());
        assertEquals(4.0, response.getData().getAvgApplicationsPerProject(), 1e-9);
        assertEquals(
                Map.of(
                        ProjectStatus.DRAFT.name(),
                        1L,
                        ProjectStatus.OPEN.name(),
                        10L,
                        ProjectStatus.IN_PROGRESS.name(),
                        5L,
                        ProjectStatus.COMPLETED.name(),
                        3L,
                        ProjectStatus.CANCELLED.name(),
                        2L),
                response.getData().getProjectsByStatus());
        assertEquals(
                Map.of("AI", 2L, "UNCATEGORIZED", 1L), response.getData().getProjectsByCategory());
    }

    @Test
    @DisplayName("Should return zero average when there are no projects")
    void shouldReturnZeroAverageWhenNoProjects() {
        for (ProjectStatus status : ProjectStatus.values()) {
            when(projectRepository.countByStatus(status)).thenReturn(0L);
        }
        when(projectRepository.findAll()).thenReturn(List.of());
        when(projectRepository.count()).thenReturn(0L);
        when(applicationRepository.count()).thenReturn(0L);

        ApiResponse<ProjectStatsDTO> response = handler.handle(new GetProjectStatsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertEquals(0L, response.getData().getTotalProjects());
        assertEquals(0.0, response.getData().getAvgApplicationsPerProject(), 1e-9);
        assertEquals(
                ProjectStatus.values().length, response.getData().getProjectsByStatus().size());
        assertTrue(response.getData().getProjectsByCategory().isEmpty());
    }

    private ProjectEntity projectWithCategory(String category) {
        ProjectEntity project = new ProjectEntity();
        project.setCategory(category);
        return project;
    }
}
