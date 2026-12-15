package com.iyte_yazilim.proje_pazari.application.queries.getAuditLogs;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.AuditLogDTO;
import com.iyte_yazilim.proje_pazari.application.dtos.PagedResponse;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.AuditLogRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.AuditLogEntity;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class GetAuditLogsHandlerTest {

    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private GetAuditLogsHandler handler;

    @Test
    @DisplayName("Should pass filters and pagination to repository and map DTO fields")
    void shouldPassFiltersAndMapDto() {
        LocalDateTime timestamp = LocalDateTime.of(2026, 3, 1, 14, 0);
        AuditLogEntity entity =
                AuditLogEntity.builder()
                        .id("log-1")
                        .action("DELETE_PROJECT")
                        .entityType("PROJECT")
                        .entityId("project-1")
                        .performedBy("admin-1")
                        .ipAddress("10.0.0.1")
                        .timestamp(timestamp)
                        .details("{\"reason\":\"spam\"}")
                        .status("SUCCESS")
                        .build();
        Page<AuditLogEntity> page = new PageImpl<>(List.of(entity), PageRequest.of(3, 25), 76L);
        when(auditLogRepository.findWithFilters(
                        eq("DELETE_PROJECT"),
                        eq("admin-1"),
                        eq("PROJECT"),
                        eq("project-1"),
                        any(Pageable.class)))
                .thenReturn(page);

        GetAuditLogsQuery query =
                new GetAuditLogsQuery(3, 25, "DELETE_PROJECT", "admin-1", "PROJECT", "project-1");
        ApiResponse<PagedResponse<AuditLogDTO>> response = handler.handle(query);

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Audit logs retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(1, response.getData().getContent().size());
        assertEquals(3, response.getData().getPage());
        assertEquals(25, response.getData().getSize());
        assertEquals(76L, response.getData().getTotalElements());
        assertEquals(4, response.getData().getTotalPages());

        AuditLogDTO dto = response.getData().getContent().get(0);
        assertEquals("log-1", dto.id());
        assertEquals("DELETE_PROJECT", dto.action());
        assertEquals("PROJECT", dto.entityType());
        assertEquals("project-1", dto.entityId());
        assertEquals("admin-1", dto.performedBy());
        assertEquals("10.0.0.1", dto.ipAddress());
        assertEquals(timestamp, dto.timestamp());
        assertEquals("{\"reason\":\"spam\"}", dto.details());
        assertEquals("SUCCESS", dto.status());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(auditLogRepository)
                .findWithFilters(
                        eq("DELETE_PROJECT"),
                        eq("admin-1"),
                        eq("PROJECT"),
                        eq("project-1"),
                        captor.capture());
        assertEquals(3, captor.getValue().getPageNumber());
        assertEquals(25, captor.getValue().getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort().getOrderFor("timestamp").getDirection());
    }

    @Test
    @DisplayName("Should pass null filters through and return empty page when no logs")
    void shouldReturnEmptyPageWhenNoLogs() {
        Page<AuditLogEntity> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0L);
        when(auditLogRepository.findWithFilters(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ApiResponse<PagedResponse<AuditLogDTO>> response =
                handler.handle(new GetAuditLogsQuery(0, 20, null, null, null, null));

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().getContent().isEmpty());
        assertEquals(0L, response.getData().getTotalElements());
        assertEquals(0, response.getData().getTotalPages());
        verify(auditLogRepository)
                .findWithFilters(
                        isNull(String.class),
                        isNull(String.class),
                        isNull(String.class),
                        isNull(String.class),
                        any(Pageable.class));
    }
}
