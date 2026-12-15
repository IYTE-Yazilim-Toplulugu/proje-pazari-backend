package com.iyte_yazilim.proje_pazari.application.queries.getUserStats;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.UserStatsDTO;
import com.iyte_yazilim.proje_pazari.domain.enums.RoleType;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetUserStatsHandlerTest {

    @Mock private UserRepository userRepository;

    @InjectMocks private GetUserStatsHandler handler;

    @Test
    @DisplayName("Should aggregate users by role and email domain")
    void shouldAggregateUsersByRoleAndDomain() {
        when(userRepository.countByRole(RoleType.USER)).thenReturn(80L);
        when(userRepository.countByRole(RoleType.ADMIN)).thenReturn(20L);
        when(userRepository.count()).thenReturn(103L);
        when(userRepository.countByIsActive(true)).thenReturn(90L);
        when(userRepository.countByIsActive(false)).thenReturn(13L);
        when(userRepository.findAll())
                .thenReturn(
                        List.of(
                                userWithEmail("a@std.iyte.edu.tr"),
                                userWithEmail("b@std.iyte.edu.tr"),
                                userWithEmail("c@gmail.com")));

        ApiResponse<UserStatsDTO> response = handler.handle(new GetUserStatsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("User statistics retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(103L, response.getData().getTotalUsers());
        assertEquals(90L, response.getData().getActiveUsers());
        assertEquals(13L, response.getData().getInactiveUsers());
        assertEquals(
                Map.of(RoleType.USER.name(), 80L, RoleType.ADMIN.name(), 20L),
                response.getData().getUsersByRole());
        // Handler keeps the '@' prefix from substring(indexOf('@')).
        assertEquals(
                Map.of("@std.iyte.edu.tr", 2L, "@gmail.com", 1L),
                response.getData().getUsersByEmailDomain());
    }

    @Test
    @DisplayName("Should return zeroed stats and empty domain map when no users")
    void shouldReturnEmptyStatsWhenNoUsers() {
        when(userRepository.countByRole(RoleType.USER)).thenReturn(0L);
        when(userRepository.countByRole(RoleType.ADMIN)).thenReturn(0L);
        when(userRepository.count()).thenReturn(0L);
        when(userRepository.countByIsActive(true)).thenReturn(0L);
        when(userRepository.countByIsActive(false)).thenReturn(0L);
        when(userRepository.findAll()).thenReturn(List.of());

        ApiResponse<UserStatsDTO> response = handler.handle(new GetUserStatsQuery());

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertEquals(0L, response.getData().getTotalUsers());
        assertEquals(0L, response.getData().getActiveUsers());
        assertEquals(0L, response.getData().getInactiveUsers());
        assertEquals(RoleType.values().length, response.getData().getUsersByRole().size());
        assertTrue(response.getData().getUsersByEmailDomain().isEmpty());
    }

    private UserEntity userWithEmail(String email) {
        UserEntity user = new UserEntity();
        user.setEmail(email);
        return user;
    }

    @Test
    @DisplayName("Should group users with a missing or malformed email under 'unknown'")
    void shouldNotFailOnMalformedEmails() {
        UserEntity noAt = new UserEntity();
        noAt.setEmail("not-an-email");
        UserEntity noEmail = new UserEntity();
        UserEntity valid = new UserEntity();
        valid.setEmail("a@std.iyte.edu.tr");
        when(userRepository.findAll()).thenReturn(List.of(noAt, noEmail, valid));

        ApiResponse<UserStatsDTO> response = handler.handle(new GetUserStatsQuery());

        assertEquals(
                Map.of("unknown", 2L, "@std.iyte.edu.tr", 1L),
                response.getData().getUsersByEmailDomain());
    }
}
