package com.iyte_yazilim.proje_pazari.application.commands.deactivateAccount;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.github.f4b6a3.ulid.Ulid;
import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.services.FileStorageService;
import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.entities.User;
import com.iyte_yazilim.proje_pazari.domain.events.UserDeactivatedEvent;
import com.iyte_yazilim.proje_pazari.domain.events.UserDeletedEvent;
import com.iyte_yazilim.proje_pazari.domain.exceptions.IllegalUserStateException;
import com.iyte_yazilim.proje_pazari.domain.exceptions.UserNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.mappers.UserMapper;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class DeactivateAccountHandlerTest {

    @Mock private UserRepository userRepository;
    @Mock private UserMapper userMapper;
    @Mock private MessageService messageService;
    @Mock private ApplicationEventPublisher applicationEventPublisher;
    @Mock private FileStorageService fileStorageService;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private DeactivateAccountHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(messageService.getMessage("user.not.found")).thenReturn("User not found");
        lenient()
                .when(messageService.getMessage("user.account.deactivated"))
                .thenReturn("Account deactivated successfully");
    }

    private User createDomainUser(boolean active) {
        User user = new User("test@std.iyte.edu.tr", "pw", "Test", "User");
        user.reconstituteActive(active);
        return user;
    }

    @Test
    @DisplayName("Should deactivate account successfully with reason")
    void shouldDeactivateAccount_whenUserExistsWithReason() {
        // Given
        String userId = Ulid.fast().toString();
        String reason = "No longer using the platform";
        DeactivateAccountCommand command = new DeactivateAccountCommand(userId, reason);

        UserEntity userEntity = new UserEntity();
        userEntity.setId(userId);
        userEntity.setEmail("test@std.iyte.edu.tr");
        userEntity.setIsActive(true);

        User domainUser = createDomainUser(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(userEntity));
        when(userMapper.entityToDomain(userEntity)).thenReturn(domainUser);

        // When
        ApiResponse<Void> response = handler.handle(command);

        // Then
        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Account deactivated successfully", response.getMessage());
        assertFalse(domainUser.isActive());
        verify(userMapper).applyDomainToEntity(domainUser, userEntity);
        verify(userRepository).save(userEntity);
        verify(applicationEventPublisher, times(2)).publishEvent((Object) any());
    }

    @Test
    @DisplayName("Should deactivate account successfully without reason")
    void shouldDeactivateAccount_whenUserExistsWithoutReason() {
        // Given
        String userId = Ulid.fast().toString();
        DeactivateAccountCommand command = new DeactivateAccountCommand(userId, null);

        UserEntity userEntity = new UserEntity();
        userEntity.setId(userId);
        userEntity.setEmail("test@std.iyte.edu.tr");
        userEntity.setIsActive(true);

        User domainUser = createDomainUser(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(userEntity));
        when(userMapper.entityToDomain(userEntity)).thenReturn(domainUser);

        // When
        ApiResponse<Void> response = handler.handle(command);

        // Then
        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Account deactivated successfully", response.getMessage());
        assertFalse(domainUser.isActive());
        verify(userRepository).save(userEntity);
        verify(applicationEventPublisher, times(2)).publishEvent((Object) any());
    }

    @Test
    @DisplayName("Should deactivate account when reason is blank")
    void shouldDeactivateAccount_whenReasonIsBlank() {
        // Given
        String userId = Ulid.fast().toString();
        DeactivateAccountCommand command = new DeactivateAccountCommand(userId, "   ");

        UserEntity userEntity = new UserEntity();
        userEntity.setId(userId);
        userEntity.setEmail("test@std.iyte.edu.tr");
        userEntity.setIsActive(true);

        User domainUser = createDomainUser(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(userEntity));
        when(userMapper.entityToDomain(userEntity)).thenReturn(domainUser);

        // When
        ApiResponse<Void> response = handler.handle(command);

        // Then
        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertFalse(domainUser.isActive());
        verify(userRepository).save(userEntity);
        verify(applicationEventPublisher, times(2)).publishEvent((Object) any());
    }

    @Test
    @DisplayName("Should throw UserNotFoundException when user does not exist")
    void shouldThrowException_whenUserNotFound() {
        // Given
        String nonExistentUserId = Ulid.fast().toString();
        DeactivateAccountCommand command =
                new DeactivateAccountCommand(nonExistentUserId, "Leaving");

        when(userRepository.findById(nonExistentUserId)).thenReturn(Optional.empty());

        // When & Then
        assertThrows(UserNotFoundException.class, () -> handler.handle(command));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw IllegalUserStateException when already inactive")
    void shouldThrowException_whenAlreadyInactive() {
        // Given
        String userId = Ulid.fast().toString();
        DeactivateAccountCommand command = new DeactivateAccountCommand(userId, "Re-deactivating");

        UserEntity userEntity = new UserEntity();
        userEntity.setId(userId);
        userEntity.setIsActive(false);

        User domainUser = createDomainUser(false);

        when(userRepository.findById(userId)).thenReturn(Optional.of(userEntity));
        when(userMapper.entityToDomain(userEntity)).thenReturn(domainUser);

        // When & Then — domain aggregate now guards against double-deactivation
        assertThrows(IllegalUserStateException.class, () -> handler.handle(command));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should anonymise personal data, clear 2FA, delete avatar and revoke sessions")
    void shouldAnonymise_whenUserDeletesOwnAccount() {
        // Given — a fully populated user
        String userId = Ulid.fast().toString();
        String originalEmail = "real.person@std.iyte.edu.tr";
        String avatarPath = "proje-pazari-avatars/users/" + userId + "/avatar-old.jpg";
        DeactivateAccountCommand command = new DeactivateAccountCommand(userId, "Deleting my data");

        UserEntity userEntity = new UserEntity();
        userEntity.setId(userId);
        userEntity.setEmail(originalEmail);
        userEntity.setPassword("old-password-hash");
        userEntity.setFirstName("Real");
        userEntity.setLastName("Person");
        userEntity.setDescription("personal bio");
        userEntity.setLinkedinUrl("https://linkedin.com/in/realperson");
        userEntity.setGithubUrl("https://github.com/realperson");
        userEntity.setProfilePictureUrl(avatarPath);
        userEntity.setTwoFactorEnabled(true);
        userEntity.setTwoFactorSecret("totp-secret");
        userEntity.setIsActive(true);

        User domainUser = createDomainUser(true);
        domainUser.setPassword("old-password-hash");
        domainUser.setDescription("personal bio");
        domainUser.setLinkedinUrl("https://linkedin.com/in/realperson");
        domainUser.setGithubUrl("https://github.com/realperson");
        domainUser.setProfilePictureUrl(avatarPath);

        when(userRepository.findById(userId)).thenReturn(Optional.of(userEntity));
        when(userMapper.entityToDomain(userEntity)).thenReturn(domainUser);
        when(passwordEncoder.encode(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn("random-password-hash");

        // When
        ApiResponse<Void> response = handler.handle(command);

        // Then — account deactivated and personal data anonymised on the persisted entity
        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertFalse(domainUser.isActive());

        assertEquals("deleted-" + userId + "@deleted.invalid", userEntity.getEmail());
        assertEquals("Silinmiş", userEntity.getFirstName());
        assertEquals("Kullanıcı", userEntity.getLastName());
        assertNull(userEntity.getDescription());
        assertNull(userEntity.getLinkedinUrl());
        assertNull(userEntity.getGithubUrl());
        assertNull(userEntity.getProfilePictureUrl());
        assertNotEquals("old-password-hash", userEntity.getPassword());
        assertNull(userEntity.getTwoFactorSecret());
        assertFalse(userEntity.isTwoFactorEnabled());
        assertFalse(userEntity.getIsActive());

        // Profile picture file removed from storage
        verify(fileStorageService).deleteFile(avatarPath);
        verify(userRepository).save(userEntity);

        // Session revocation (original e-mail) + Elasticsearch index removal events published.
        // Consent records are not touched by this handler (no consent repository involved).
        org.mockito.ArgumentCaptor<Object> eventCaptor =
                org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(applicationEventPublisher, times(2)).publishEvent(eventCaptor.capture());
        List<Object> events = eventCaptor.getAllValues();
        assertInstanceOf(UserDeactivatedEvent.class, events.get(0));
        assertEquals(originalEmail, ((UserDeactivatedEvent) events.get(0)).getEmail());
        assertInstanceOf(UserDeletedEvent.class, events.get(1));
        assertEquals(userId, ((UserDeletedEvent) events.get(1)).getUserId());
    }
}
