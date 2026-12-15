package com.iyte_yazilim.proje_pazari.application.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/** The authenticated user's own data, exported as JSON (KVKK data-portability request). */
@Schema(description = "KVKK data export of the authenticated user")
public record UserDataExportDTO(
        @Schema(description = "User ID") String userId,
        @Schema(description = "E-mail address") String email,
        @Schema(description = "First name") String firstName,
        @Schema(description = "Last name") String lastName,
        @Schema(description = "Biography / description") String description,
        @Schema(description = "Profile picture URL") String profilePictureUrl,
        @Schema(description = "LinkedIn URL") String linkedinUrl,
        @Schema(description = "GitHub URL") String githubUrl,
        @Schema(description = "Preferred language") String preferredLanguage,
        @Schema(description = "Account creation date") LocalDateTime createdAt,
        @Schema(description = "Accepted legal-document consents") List<ConsentExport> consents,
        @Schema(description = "Projects owned by the user") List<ProjectExport> projects,
        @Schema(description = "Project applications submitted by the user")
                List<ApplicationExport> applications) {

    @Schema(description = "A consent record accepted by the user")
    public record ConsentExport(
            @Schema(description = "Consent type") String consentType,
            @Schema(description = "Accepted document version") String documentVersion,
            @Schema(description = "Acceptance date") LocalDateTime acceptedAt) {}

    @Schema(description = "A project owned by the user")
    public record ProjectExport(
            @Schema(description = "Project ID") String id,
            @Schema(description = "Project title") String title,
            @Schema(description = "Project status") String status,
            @Schema(description = "Project creation date") LocalDateTime createdAt) {}

    @Schema(description = "An application submitted by the user")
    public record ApplicationExport(
            @Schema(description = "Project ID the application was submitted to") String projectId,
            @Schema(description = "Application status") String status,
            @Schema(description = "Application date") LocalDateTime createdAt) {}
}
