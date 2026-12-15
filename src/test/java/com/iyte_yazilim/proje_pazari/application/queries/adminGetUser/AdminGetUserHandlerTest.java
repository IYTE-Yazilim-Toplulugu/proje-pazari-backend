package com.iyte_yazilim.proje_pazari.application.queries.adminGetUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ErrorCode;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.UserAdminDTO;
import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.enums.RoleType;
import com.iyte_yazilim.proje_pazari.domain.exceptions.UserNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminGetUserHandlerTest {

    @Mock private UserRepository userRepository;

    @Mock private MessageService messageService;

    @InjectMocks private AdminGetUserHandler handler;

    @Test
    @DisplayName("Should return admin DTO with project and application counts when user exists")
    void shouldReturnAdminDtoWhenUserExists() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 5, 1, 10, 0);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 1, 1, 10, 0);

        UserEntity user = new UserEntity();
        user.setId("user-1");
        user.setEmail("admin@example.com");
        user.setFirstName("Ada");
        user.setLastName("Yilmaz");
        user.setDescription("bio");
        user.setProfilePictureUrl("https://example.com/pic.png");
        user.setLinkedinUrl("https://linkedin.example/ada");
        user.setGithubUrl("https://github.example/ada");
        user.setRoles(Set.of(RoleType.USER, RoleType.ADMIN));
        user.setIsActive(false);
        user.setCreatedAt(createdAt);
        user.setUpdatedAt(updatedAt);

        when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
        when(userRepository.countProjectsByUserId("user-1")).thenReturn(7);
        when(userRepository.countApplicationsByUserId("user-1")).thenReturn(9);
        when(messageService.getMessage("user.retrieved.success")).thenReturn("User retrieved");

        ApiResponse<UserAdminDTO> response = handler.handle(new AdminGetUserQuery("user-1"));

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("User retrieved", response.getMessage());
        assertNotNull(response.getData());
        UserAdminDTO dto = response.getData();
        assertEquals("user-1", dto.userId());
        assertEquals("admin@example.com", dto.email());
        assertEquals("Ada", dto.firstName());
        assertEquals("Yilmaz", dto.lastName());
        assertEquals("bio", dto.description());
        assertEquals("https://example.com/pic.png", dto.profilePictureUrl());
        assertEquals("https://linkedin.example/ada", dto.linkedinUrl());
        assertEquals("https://github.example/ada", dto.githubUrl());
        assertEquals(Set.of(RoleType.USER, RoleType.ADMIN), dto.roles());
        assertEquals(Boolean.FALSE, dto.isActive());
        assertEquals(createdAt, dto.createdAt());
        assertEquals(updatedAt, dto.updatedAt());
        assertEquals(7, dto.projectCount());
        assertEquals(9, dto.applicationCount());
        verify(userRepository).findById("user-1");
        verify(userRepository).countProjectsByUserId("user-1");
        verify(userRepository).countApplicationsByUserId("user-1");
    }

    @Test
    @DisplayName("Should throw UserNotFoundException when user does not exist")
    void shouldThrowWhenUserNotFound() {
        when(userRepository.findById("missing-1")).thenReturn(Optional.empty());

        AdminGetUserQuery query = new AdminGetUserQuery("missing-1");
        UserNotFoundException exception =
                assertThrows(UserNotFoundException.class, () -> handler.handle(query));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
        assertTrue(exception.getMessage().contains("missing-1"));
        verify(userRepository, never()).countProjectsByUserId(anyString());
        verify(userRepository, never()).countApplicationsByUserId(anyString());
        verifyNoInteractions(messageService);
    }
}
