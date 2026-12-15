package com.iyte_yazilim.proje_pazari.application.queries.getMaintenanceStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.SystemConfigRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.SystemConfigEntity;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetMaintenanceStatusHandlerTest {

    @Mock private SystemConfigRepository systemConfigRepository;

    @InjectMocks private GetMaintenanceStatusHandler handler;

    @Test
    @DisplayName("Should report enabled when maintenance config value is true case-insensitively")
    void shouldReportEnabledWhenValueIsTrue() {
        LocalDateTime updatedAt = LocalDateTime.of(2026, 4, 1, 12, 0);
        SystemConfigEntity config =
                SystemConfigEntity.builder()
                        .id("cfg-1")
                        .configKey("maintenanceMode")
                        .configValue("TRUE")
                        .updatedAt(updatedAt)
                        .build();
        when(systemConfigRepository.findByConfigKey("maintenanceMode"))
                .thenReturn(Optional.of(config));

        ApiResponse<Map<String, Object>> response = handler.handle(new GetMaintenanceStatusQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Maintenance status retrieved", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(Boolean.TRUE, response.getData().get("enabled"));
        assertEquals(updatedAt, response.getData().get("updatedAt"));
        verify(systemConfigRepository).findByConfigKey("maintenanceMode");
    }

    @Test
    @DisplayName("Should report disabled when maintenance config value is not true")
    void shouldReportDisabledWhenValueIsFalse() {
        LocalDateTime updatedAt = LocalDateTime.of(2026, 4, 2, 12, 0);
        SystemConfigEntity config =
                SystemConfigEntity.builder()
                        .id("cfg-1")
                        .configKey("maintenanceMode")
                        .configValue("false")
                        .updatedAt(updatedAt)
                        .build();
        when(systemConfigRepository.findByConfigKey("maintenanceMode"))
                .thenReturn(Optional.of(config));

        ApiResponse<Map<String, Object>> response = handler.handle(new GetMaintenanceStatusQuery());

        assertNotNull(response.getData());
        assertEquals(Boolean.FALSE, response.getData().get("enabled"));
        assertEquals(updatedAt, response.getData().get("updatedAt"));
    }

    @Test
    @DisplayName("Should report disabled with null updatedAt when config is absent")
    void shouldReportDisabledWhenConfigAbsent() {
        when(systemConfigRepository.findByConfigKey("maintenanceMode"))
                .thenReturn(Optional.empty());

        ApiResponse<Map<String, Object>> response = handler.handle(new GetMaintenanceStatusQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertEquals(Boolean.FALSE, response.getData().get("enabled"));
        assertTrue(response.getData().containsKey("updatedAt"));
        assertNull(response.getData().get("updatedAt"));
    }
}
