package com.iyte_yazilim.proje_pazari.application.queries.getApplicationStats;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.ApplicationStatsDTO;
import com.iyte_yazilim.proje_pazari.domain.enums.ApplicationStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectApplicationRepository;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetApplicationStatsHandlerTest {

    @Mock private ProjectApplicationRepository applicationRepository;

    @InjectMocks private GetApplicationStatsHandler handler;

    @Test
    @DisplayName("Should aggregate applications by status and compute acceptance rate")
    void shouldAggregateByStatusAndComputeAcceptanceRate() {
        when(applicationRepository.countByStatus(ApplicationStatus.PENDING)).thenReturn(40L);
        when(applicationRepository.countByStatus(ApplicationStatus.APPROVED)).thenReturn(30L);
        when(applicationRepository.countByStatus(ApplicationStatus.REJECTED)).thenReturn(20L);
        when(applicationRepository.countByStatus(ApplicationStatus.WITHDRAWN)).thenReturn(10L);
        when(applicationRepository.count()).thenReturn(100L);

        ApiResponse<ApplicationStatsDTO> response = handler.handle(new GetApplicationStatsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Application statistics retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(100L, response.getData().getTotalApplications());
        assertEquals(30.0, response.getData().getAcceptanceRate(), 1e-9);
        assertEquals(
                Map.of(
                        ApplicationStatus.PENDING.name(),
                        40L,
                        ApplicationStatus.APPROVED.name(),
                        30L,
                        ApplicationStatus.REJECTED.name(),
                        20L,
                        ApplicationStatus.WITHDRAWN.name(),
                        10L),
                response.getData().getApplicationsByStatus());
    }

    @Test
    @DisplayName("Should return zero acceptance rate when there are no applications")
    void shouldReturnZeroAcceptanceRateWhenNoApplications() {
        for (ApplicationStatus status : ApplicationStatus.values()) {
            when(applicationRepository.countByStatus(status)).thenReturn(0L);
        }
        when(applicationRepository.count()).thenReturn(0L);

        ApiResponse<ApplicationStatsDTO> response = handler.handle(new GetApplicationStatsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertEquals(0L, response.getData().getTotalApplications());
        assertEquals(0.0, response.getData().getAcceptanceRate(), 1e-9);
        assertEquals(
                ApplicationStatus.values().length,
                response.getData().getApplicationsByStatus().size());
        assertTrue(
                response.getData().getApplicationsByStatus().values().stream()
                        .allMatch(value -> value == 0L));
    }
}
