package com.iyte_yazilim.proje_pazari.application.queries.suggestProjects;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.services.ProjectSearchService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SuggestProjectsHandlerTest {

    @Mock private ProjectSearchService searchService;

    @InjectMocks private SuggestProjectsHandler handler;

    @Test
    @DisplayName("Should pass query text to search service and return suggestions")
    void shouldPassQueryToSearchServiceAndReturnSuggestions() {
        List<String> suggestions = List.of("Java Projesi", "Java Kutuphanesi");
        when(searchService.getSuggestions("java")).thenReturn(suggestions);

        SuggestProjectsQuery query = new SuggestProjectsQuery("java");
        ApiResponse<List<String>> response = handler.handle(query);

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Suggestions retrieved successfully", response.getMessage());
        assertEquals(suggestions, response.getData());
        assertEquals("java", query.q());
        verify(searchService).getSuggestions("java");
    }

    @Test
    @DisplayName("Should return empty list when search service returns no suggestions")
    void shouldReturnEmptyWhenNoSuggestions() {
        when(searchService.getSuggestions("xyz-no-match")).thenReturn(List.of());

        ApiResponse<List<String>> response =
                handler.handle(new SuggestProjectsQuery("xyz-no-match"));

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().isEmpty());
        verify(searchService).getSuggestions("xyz-no-match");
    }
}
