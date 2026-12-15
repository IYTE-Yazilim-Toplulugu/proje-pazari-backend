package com.iyte_yazilim.proje_pazari.application.queries.getScheduledEmails;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.ScheduledEmailDTO;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ScheduledEmailRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ScheduledEmailEntity;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetScheduledEmailsHandlerTest {

    @Mock private ScheduledEmailRepository scheduledEmailRepository;

    @InjectMocks private GetScheduledEmailsHandler handler;

    @Test
    @DisplayName("Should map all scheduled email entities to DTOs")
    void shouldMapAllScheduledEmails() {
        LocalDateTime scheduledAt = LocalDateTime.of(2026, 5, 1, 9, 0);
        LocalDateTime createdAt = LocalDateTime.of(2026, 4, 30, 9, 0);
        ScheduledEmailEntity first =
                ScheduledEmailEntity.builder()
                        .id("mail-1")
                        .subject("Launch")
                        .body("Hello")
                        .targetRole("USER")
                        .scheduledAt(scheduledAt)
                        .status("PENDING")
                        .createdBy("admin-1")
                        .createdAt(createdAt)
                        .build();
        ScheduledEmailEntity second =
                ScheduledEmailEntity.builder()
                        .id("mail-2")
                        .subject("Reminder")
                        .body("Deadline soon")
                        .targetRole("ADMIN")
                        .scheduledAt(scheduledAt.plusDays(1))
                        .status("SENT")
                        .createdBy("admin-2")
                        .createdAt(createdAt.plusHours(1))
                        .build();
        when(scheduledEmailRepository.findAll()).thenReturn(List.of(first, second));

        ApiResponse<List<ScheduledEmailDTO>> response =
                handler.handle(new GetScheduledEmailsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Scheduled emails retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(2, response.getData().size());

        ScheduledEmailDTO dto = response.getData().get(0);
        assertEquals("mail-1", dto.id());
        assertEquals("Launch", dto.subject());
        assertEquals("Hello", dto.body());
        assertEquals("USER", dto.targetRole());
        assertEquals(scheduledAt, dto.scheduledAt());
        assertEquals("PENDING", dto.status());
        assertEquals("admin-1", dto.createdBy());
        assertEquals(createdAt, dto.createdAt());

        ScheduledEmailDTO secondDto = response.getData().get(1);
        assertEquals("mail-2", secondDto.id());
        assertEquals("SENT", secondDto.status());
        assertEquals("ADMIN", secondDto.targetRole());
    }

    @Test
    @DisplayName("Should return empty list when no scheduled emails exist")
    void shouldReturnEmptyListWhenNoEmails() {
        when(scheduledEmailRepository.findAll()).thenReturn(List.of());

        ApiResponse<List<ScheduledEmailDTO>> response =
                handler.handle(new GetScheduledEmailsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().isEmpty());
    }
}
