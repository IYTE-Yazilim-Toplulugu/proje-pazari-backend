package com.iyte_yazilim.proje_pazari.presentation.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerNotFoundTest {

    @Test
    void unmappedPathIsNotFoundNotServerError() {
        MessageService messages = mock(MessageService.class);
        when(messages.getMessage(anyString())).thenReturn("Kaynak bulunamadı");
        var handler = new GlobalExceptionHandler(messages);

        var response =
                handler.handleNoResourceFound(
                        new NoResourceFoundException(
                                HttpMethod.GET, "/v3/api-docs", "v3/api-docs"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
