package com.iyte_yazilim.proje_pazari.application.queries.getUserProfile;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.IRequestHandler;
import com.iyte_yazilim.proje_pazari.application.dtos.ProjectSummaryDTO;
import com.iyte_yazilim.proje_pazari.application.dtos.UserProfileDTO;
import com.iyte_yazilim.proje_pazari.application.services.MessageService;
import com.iyte_yazilim.proje_pazari.domain.enums.RoleType;
import com.iyte_yazilim.proje_pazari.domain.exceptions.UserNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GetUserProfileHandler
        implements IRequestHandler<GetUserProfileQuery, ApiResponse<UserProfileDTO>> {

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final MessageService messageService;

    @Override
    public ApiResponse<UserProfileDTO> handle(GetUserProfileQuery query) {
        UserEntity user = userRepository.findById(query.userId()).orElse(null);

        if (user == null) {
            // Enumeration-safe: the looked-up id is kept out of the response (logs only).
            throw new UserNotFoundException();
        }

        // Get user statistics
        int projectsCreated = userRepository.countProjectsByUserId(query.userId());
        int applicationsSubmitted = userRepository.countApplicationsByUserId(query.userId());

        // Get user's projects using optimized query
        List<ProjectEntity> projectEntities = projectRepository.findByOwnerId(query.userId());

        List<ProjectSummaryDTO> projects =
                projectEntities.stream()
                        .map(
                                p ->
                                        new ProjectSummaryDTO(
                                                p.getId(),
                                                p.getTitle(),
                                                p.getDescription(),
                                                p.getStatus().name(),
                                                p.getCreatedAt()))
                        .collect(Collectors.toList());

        String role = user.getRoles().contains(RoleType.ADMIN) ? "ADMIN" : "USER";

        // KVKK: the email is returned only to the profile owner (/users/me). For other
        // authenticated users and anonymous callers it stays null. Nulling the field was
        // preferred over a separate public DTO because this handler builds UserProfileDTO by
        // hand (no MapStruct mapper for profiles) and a new DTO type would change every
        // return type in the controller, queries and tests.
        String email = query.userId().equals(query.requesterUserId()) ? user.getEmail() : null;

        UserProfileDTO profile =
                new UserProfileDTO(
                        user.getId(),
                        email,
                        user.getFirstName(),
                        user.getLastName(),
                        (user.getFirstName() != null && user.getLastName() != null)
                                ? user.getFirstName() + " " + user.getLastName()
                                : null,
                        user.getDescription(),
                        user.getProfilePictureUrl(),
                        user.getLinkedinUrl(),
                        user.getGithubUrl(),
                        user.getPreferredLanguage(),
                        user.getCreatedAt(),
                        projectsCreated,
                        applicationsSubmitted,
                        projects,
                        role);

        return ApiResponse.success(profile, messageService.getMessage("user.retrieved.success"));
    }
}
