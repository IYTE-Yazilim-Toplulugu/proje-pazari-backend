package com.iyte_yazilim.proje_pazari.application.queries.getSystemConfig;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.SystemConfigDTO;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.SystemConfigRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.SystemConfigEntity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetSystemConfigHandlerTest {

    @Mock private SystemConfigRepository systemConfigRepository;

    @InjectMocks private GetSystemConfigHandler handler;

    @Test
    @DisplayName("Should map all config entities to key-value map")
    void shouldMapAllConfigs() {
        when(systemConfigRepository.findAll())
                .thenReturn(
                        List.of(
                                config("maintenanceMode", "false"),
                                config("maxProjectsPerUser", "10")));

        ApiResponse<SystemConfigDTO> response = handler.handle(new GetSystemConfigQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("System configuration retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(
                Map.of("maintenanceMode", "false", "maxProjectsPerUser", "10"),
                response.getData().configs());
    }

    @Test
    @DisplayName("Should return empty config map when no configs exist")
    void shouldReturnEmptyMapWhenNoConfigs() {
        when(systemConfigRepository.findAll()).thenReturn(List.of());

        ApiResponse<SystemConfigDTO> response = handler.handle(new GetSystemConfigQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertNotNull(response.getData().configs());
        assertTrue(response.getData().configs().isEmpty());
    }

    private SystemConfigEntity config(String key, String value) {
        return SystemConfigEntity.builder().configKey(key).configValue(value).build();
    }
}
