package com.iyte_yazilim.proje_pazari.application.queries.getFlaggedContent;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.FlaggedContentDTO;
import com.iyte_yazilim.proje_pazari.application.dtos.PagedResponse;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.FlaggedContentRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.FlaggedContentEntity;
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
class GetFlaggedContentHandlerTest {

    @Mock private FlaggedContentRepository flaggedContentRepository;

    @InjectMocks private GetFlaggedContentHandler handler;

    @Test
    @DisplayName("Should pass filters and pagination to repository and map DTO fields")
    void shouldPassFiltersAndPaginationAndMapDto() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 10, 9, 30);
        LocalDateTime reviewedAt = LocalDateTime.of(2026, 1, 11, 10, 0);
        FlaggedContentEntity entity =
                FlaggedContentEntity.builder()
                        .id("flag-1")
                        .contentType("PROJECT")
                        .contentId("project-1")
                        .reason("SPAM")
                        .reportedBy("reporter-1")
                        .status("PENDING")
                        .reviewedBy("admin-1")
                        .reviewNote("needs review")
                        .createdAt(createdAt)
                        .reviewedAt(reviewedAt)
                        .build();
        Page<FlaggedContentEntity> page =
                new PageImpl<>(List.of(entity), PageRequest.of(1, 5), 11L);
        when(flaggedContentRepository.findWithFilters(
                        eq("PENDING"), eq("PROJECT"), any(Pageable.class)))
                .thenReturn(page);

        GetFlaggedContentQuery query = new GetFlaggedContentQuery(1, 5, "PENDING", "PROJECT");
        ApiResponse<PagedResponse<FlaggedContentDTO>> response = handler.handle(query);

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Flagged content retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(1, response.getData().getContent().size());
        assertEquals(1, response.getData().getPage());
        assertEquals(5, response.getData().getSize());
        assertEquals(11L, response.getData().getTotalElements());
        assertEquals(3, response.getData().getTotalPages());

        FlaggedContentDTO dto = response.getData().getContent().get(0);
        assertEquals("flag-1", dto.id());
        assertEquals("PROJECT", dto.contentType());
        assertEquals("project-1", dto.contentId());
        assertEquals("SPAM", dto.reason());
        assertEquals("reporter-1", dto.reportedBy());
        assertEquals("PENDING", dto.status());
        assertEquals("admin-1", dto.reviewedBy());
        assertEquals("needs review", dto.reviewNote());
        assertEquals(createdAt, dto.createdAt());
        assertEquals(reviewedAt, dto.reviewedAt());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(flaggedContentRepository)
                .findWithFilters(eq("PENDING"), eq("PROJECT"), captor.capture());
        assertEquals(1, captor.getValue().getPageNumber());
        assertEquals(5, captor.getValue().getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    @DisplayName("Should pass null filters through and return empty page when no flags")
    void shouldReturnEmptyPageWhenNoFlags() {
        Page<FlaggedContentEntity> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0L);
        when(flaggedContentRepository.findWithFilters(any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ApiResponse<PagedResponse<FlaggedContentDTO>> response =
                handler.handle(new GetFlaggedContentQuery(0, 20, null, null));

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().getContent().isEmpty());
        assertEquals(0, response.getData().getPage());
        assertEquals(20, response.getData().getSize());
        assertEquals(0L, response.getData().getTotalElements());
        assertEquals(0, response.getData().getTotalPages());
        verify(flaggedContentRepository)
                .findWithFilters(isNull(String.class), isNull(String.class), any(Pageable.class));
    }
}
