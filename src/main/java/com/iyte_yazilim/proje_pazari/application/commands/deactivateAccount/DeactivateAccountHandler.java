package com.iyte_yazilim.proje_pazari.application.commands.deactivateAccount;

import com.iyte_yazilim.proje_pazari.application.commands.uploadProfilePicture.AvatarPathResolver;
import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.IRequestHandler;
import com.iyte_yazilim.proje_pazari.application.services.FileStorageService;
import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.entities.User;
import com.iyte_yazilim.proje_pazari.domain.events.UserDeactivatedEvent;
import com.iyte_yazilim.proje_pazari.domain.events.UserDeletedEvent;
import com.iyte_yazilim.proje_pazari.domain.exceptions.UserNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.mappers.UserMapper;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Self-service account deletion as KVKK anonymisation: personal fields are overwritten with
 * placeholder values and the account is deactivated. Projects, project applications and consent
 * records are intentionally retained (they are other users' data / legal proof) — only the link to
 * the person is anonymised. Sessions are revoked via {@link UserDeactivatedEvent} and the
 * Elasticsearch user document is removed via {@link UserDeletedEvent}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DeactivateAccountHandler
        implements IRequestHandler<DeactivateAccountCommand, ApiResponse<Void>> {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final MessageService messageService;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional(
            timeoutString = "${spring.transaction.timeout:30}",
            rollbackFor = Exception.class,
            isolation = Isolation.READ_COMMITTED,
            propagation = Propagation.REQUIRED)
    public ApiResponse<Void> handle(DeactivateAccountCommand command) {
        UserEntity userEntity =
                userRepository
                        .findById(command.userId())
                        .orElseThrow(() -> new UserNotFoundException(command.userId()));

        if (command.reason() != null && !command.reason().isBlank()) {
            log.info("User {} deactivated account. Reason: {}", command.userId(), command.reason());
        }

        // Captured before anonymisation: the session-revocation event blacklists access tokens
        // by the (original) e-mail claim, and the stored profile picture must be deleted from
        // storage once its database reference is gone.
        String originalEmail = userEntity.getEmail();
        String originalProfilePictureUrl = userEntity.getProfilePictureUrl();

        User user = userMapper.entityToDomain(userEntity);
        user.deactivate();

        userMapper.applyDomainToEntity(user, userEntity);

        // Anonymise on the entity: two-factor data exists only there, not on the domain aggregate.
        userEntity.setEmail("deleted-" + command.userId() + "@deleted.invalid");
        userEntity.setFirstName("Silinmiş");
        userEntity.setLastName("Kullanıcı");
        userEntity.setDescription(null);
        userEntity.setProfilePictureUrl(null);
        userEntity.setLinkedinUrl(null);
        userEntity.setGithubUrl(null);
        // Random, never-disclosed value: the account can no longer be logged into.
        userEntity.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        userEntity.setTwoFactorSecret(null);
        userEntity.setTwoFactorEnabled(false);
        userEntity.setIsActive(false);
        userRepository.save(userEntity);

        if (originalProfilePictureUrl != null && !originalProfilePictureUrl.isBlank()) {
            String storagePath = AvatarPathResolver.resolveStoragePath(originalProfilePictureUrl);
            if (storagePath != null) {
                try {
                    fileStorageService.deleteFile(storagePath);
                } catch (Exception e) {
                    log.warn(
                            "Failed to delete profile picture [{}] for anonymised user {}: {}",
                            storagePath,
                            command.userId(),
                            e.getMessage(),
                            e);
                }
            }
        }

        // Revokes refresh/access sessions (UserSessionRevokedEventHandler) using the original
        // e-mail, then removes the user document from Elasticsearch (ElasticsearchEventListener
        // -> ElasticsearchSyncService.deleteUserIndex).
        applicationEventPublisher.publishEvent(
                new UserDeactivatedEvent(command.userId(), originalEmail));
        applicationEventPublisher.publishEvent(new UserDeletedEvent(command.userId()));

        return ApiResponse.success(null, messageService.getMessage("user.account.deactivated"));
    }
}
