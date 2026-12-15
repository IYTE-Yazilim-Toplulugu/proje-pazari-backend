package com.iyte_yazilim.proje_pazari.application.queries.exportMyData;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.IRequestHandler;
import com.iyte_yazilim.proje_pazari.application.dtos.UserDataExportDTO;
import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.exceptions.UserNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectApplicationRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserConsentRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class ExportMyDataHandler
        implements IRequestHandler<ExportMyDataQuery, ApiResponse<UserDataExportDTO>> {

    private final UserRepository userRepository;
    private final UserConsentRepository userConsentRepository;
    private final ProjectRepository projectRepository;
    private final ProjectApplicationRepository applicationRepository;
    private final MessageService messageService;

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<UserDataExportDTO> handle(ExportMyDataQuery query) {
        UserEntity user =
                userRepository
                        .findById(query.userId())
                        .orElseThrow(() -> new UserNotFoundException());

        List<UserDataExportDTO.ConsentExport> consents =
                userConsentRepository.findByUser_IdOrderByAcceptedAtAsc(query.userId()).stream()
                        .map(
                                c ->
                                        new UserDataExportDTO.ConsentExport(
                                                c.getConsentType() != null
                                                        ? c.getConsentType().name()
                                                        : null,
                                                c.getDocumentVersion(),
                                                c.getAcceptedAt()))
                        .toList();

        List<UserDataExportDTO.ProjectExport> projects =
                projectRepository.findByOwnerId(query.userId()).stream()
                        .map(
                                p ->
                                        new UserDataExportDTO.ProjectExport(
                                                p.getId(),
                                                p.getTitle(),
                                                p.getStatus() != null ? p.getStatus().name() : null,
                                                p.getCreatedAt()))
                        .toList();

        List<UserDataExportDTO.ApplicationExport> applications =
                applicationRepository.findByUserId(query.userId()).stream()
                        .map(
                                a ->
                                        new UserDataExportDTO.ApplicationExport(
                                                a.getProject() != null
                                                        ? a.getProject().getId()
                                                        : null,
                                                a.getStatus() != null ? a.getStatus().name() : null,
                                                a.getCreatedAt()))
                        .toList();

        UserDataExportDTO data =
                new UserDataExportDTO(
                        user.getId(),
                        user.getEmail(),
                        user.getFirstName(),
                        user.getLastName(),
                        user.getDescription(),
                        user.getProfilePictureUrl(),
                        user.getLinkedinUrl(),
                        user.getGithubUrl(),
                        user.getPreferredLanguage(),
                        user.getCreatedAt(),
                        consents,
                        projects,
                        applications);

        return ApiResponse.success(data, messageService.getMessage("user.data.exported.success"));
    }
}
