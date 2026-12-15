package com.iyte_yazilim.proje_pazari.application.queries.exportMyData;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.github.f4b6a3.ulid.Ulid;
import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.UserDataExportDTO;
import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.enums.ApplicationStatus;
import com.iyte_yazilim.proje_pazari.domain.enums.ConsentType;
import com.iyte_yazilim.proje_pazari.domain.enums.ProjectStatus;
import com.iyte_yazilim.proje_pazari.domain.exceptions.UserNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectApplicationRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserConsentRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectApplicationEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserConsentEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExportMyDataHandlerTest {

    @Mock private UserRepository userRepository;
    @Mock private UserConsentRepository userConsentRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectApplicationRepository applicationRepository;
    @Mock private MessageService messageService;

    @InjectMocks private ExportMyDataHandler handler;

    @BeforeEach
    void setUp() {
        lenient()
                .when(messageService.getMessage("user.data.exported.success"))
                .thenReturn("Your data was exported successfully");
    }

    @Test
    @DisplayName("Should export profile, consents, owned projects and applications")
    void shouldExportOwnData_whenUserExists() {
        // Given
        String userId = Ulid.fast().toString();
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime consentAt = LocalDateTime.of(2026, 1, 1, 9, 0);
        LocalDateTime applicationAt = LocalDateTime.of(2026, 2, 1, 12, 0);

        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("exportme@std.iyte.edu.tr");
        user.setFirstName("Export");
        user.setLastName("Me");
        user.setDescription("bio");
        user.setProfilePictureUrl("proje-pazari-avatars/users/" + userId + "/avatar.jpg");
        user.setLinkedinUrl("https://linkedin.com/in/exportme");
        user.setGithubUrl("https://github.com/exportme");
        user.setPreferredLanguage("tr");
        user.setCreatedAt(createdAt);

        UserConsentEntity consent = new UserConsentEntity();
        consent.setConsentType(ConsentType.PRIVACY_NOTICE);
        consent.setDocumentVersion("v1");
        consent.setAcceptedAt(consentAt);

        ProjectEntity ownedProject = new ProjectEntity();
        ownedProject.setId(Ulid.fast().toString());
        ownedProject.setTitle("My Project");
        ownedProject.setStatus(ProjectStatus.DRAFT);
        ownedProject.setCreatedAt(createdAt);

        ProjectEntity appliedProject = new ProjectEntity();
        appliedProject.setId(Ulid.fast().toString());

        ProjectApplicationEntity application = new ProjectApplicationEntity();
        application.setProject(appliedProject);
        application.setStatus(ApplicationStatus.PENDING);
        application.setCreatedAt(applicationAt);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userConsentRepository.findByUser_IdOrderByAcceptedAtAsc(userId))
                .thenReturn(List.of(consent));
        when(projectRepository.findByOwnerId(userId)).thenReturn(List.of(ownedProject));
        when(applicationRepository.findByUserId(userId)).thenReturn(List.of(application));

        // When
        ApiResponse<UserDataExportDTO> response = handler.handle(new ExportMyDataQuery(userId));

        // Then
        assertEquals(ResponseCode.SUCCESS, response.getCode());
        UserDataExportDTO data = response.getData();
        assertNotNull(data);
        assertEquals(userId, data.userId());
        assertEquals("exportme@std.iyte.edu.tr", data.email());
        assertEquals("Export", data.firstName());
        assertEquals("Me", data.lastName());
        assertEquals("bio", data.description());
        assertEquals("https://linkedin.com/in/exportme", data.linkedinUrl());
        assertEquals("https://github.com/exportme", data.githubUrl());
        assertEquals(createdAt, data.createdAt());

        assertEquals(1, data.consents().size());
        assertEquals("PRIVACY_NOTICE", data.consents().get(0).consentType());
        assertEquals("v1", data.consents().get(0).documentVersion());
        assertEquals(consentAt, data.consents().get(0).acceptedAt());

        assertEquals(1, data.projects().size());
        assertEquals(ownedProject.getId(), data.projects().get(0).id());
        assertEquals("My Project", data.projects().get(0).title());
        assertEquals("DRAFT", data.projects().get(0).status());
        assertEquals(createdAt, data.projects().get(0).createdAt());

        assertEquals(1, data.applications().size());
        assertEquals(appliedProject.getId(), data.applications().get(0).projectId());
        assertEquals("PENDING", data.applications().get(0).status());
        assertEquals(applicationAt, data.applications().get(0).createdAt());
    }

    @Test
    @DisplayName("Should throw UserNotFoundException when user does not exist")
    void shouldThrow_whenUserNotFound() {
        String userId = Ulid.fast().toString();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(
                UserNotFoundException.class, () -> handler.handle(new ExportMyDataQuery(userId)));
        verify(userConsentRepository, never()).findByUser_IdOrderByAcceptedAtAsc(any());
    }
}
