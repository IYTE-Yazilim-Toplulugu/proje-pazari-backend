package com.iyte_yazilim.proje_pazari.application.queries.getActiveSessions;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.ActiveSessionDTO;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.RefreshTokenRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.RefreshTokenEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetActiveSessionsHandlerTest {

    @Mock private RefreshTokenRepository refreshTokenRepository;

    @Mock private UserRepository userRepository;

    @InjectMocks private GetActiveSessionsHandler handler;

    @Test
    @DisplayName("Should group active non-expired tokens by user and resolve email or unknown")
    void shouldGroupActiveTokensByUser() {
        Instant oldActivity = Instant.parse("2026-01-01T10:00:00Z");
        Instant latestActivity = Instant.parse("2026-01-02T10:00:00Z");
        Instant futureExpiry = Instant.now().plusSeconds(3600);
        Instant pastExpiry = Instant.now().minusSeconds(3600);

        UserEntity user1 = new UserEntity();
        user1.setId("user-1");
        user1.setEmail("one@example.com");

        when(refreshTokenRepository.findAll())
                .thenReturn(
                        List.of(
                                token("user-1", false, futureExpiry, oldActivity),
                                token("user-1", false, futureExpiry, latestActivity),
                                token("user-1", false, pastExpiry, latestActivity),
                                token("user-2", true, futureExpiry, latestActivity),
                                token("user-3", false, futureExpiry, oldActivity)));
        when(userRepository.findById("user-1")).thenReturn(Optional.of(user1));
        when(userRepository.findById("user-3")).thenReturn(Optional.empty());

        ApiResponse<List<ActiveSessionDTO>> response = handler.handle(new GetActiveSessionsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Active sessions retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(2, response.getData().size());

        ActiveSessionDTO session1 =
                response.getData().stream()
                        .filter(dto -> dto.userId().equals("user-1"))
                        .findFirst()
                        .orElseThrow();
        assertEquals("one@example.com", session1.email());
        assertEquals(2L, session1.sessionCount());
        assertEquals(latestActivity, session1.lastActivity());

        ActiveSessionDTO session3 =
                response.getData().stream()
                        .filter(dto -> dto.userId().equals("user-3"))
                        .findFirst()
                        .orElseThrow();
        assertEquals("unknown", session3.email());
        assertEquals(1L, session3.sessionCount());
        assertEquals(oldActivity, session3.lastActivity());

        verify(userRepository, never()).findById("user-2");
    }

    @Test
    @DisplayName("Should return empty list when there are no tokens")
    void shouldReturnEmptyWhenNoTokens() {
        when(refreshTokenRepository.findAll()).thenReturn(List.of());

        ApiResponse<List<ActiveSessionDTO>> response = handler.handle(new GetActiveSessionsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().isEmpty());
        verifyNoInteractions(userRepository);
    }

    private RefreshTokenEntity token(
            String userId, boolean revoked, Instant expiresAt, Instant createdAt) {
        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUserId(userId);
        token.setRevoked(revoked);
        token.setExpiresAt(expiresAt);
        token.setCreatedAt(createdAt);
        return token;
    }
}
