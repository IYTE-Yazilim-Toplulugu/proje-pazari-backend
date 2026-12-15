package com.iyte_yazilim.proje_pazari.presentation.controllers;

import com.iyte_yazilim.proje_pazari.application.commands.flagContent.FlagContentCommand;
import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints any signed-in user can use for content (the admin side lives in AdminController). */
@RestController
@RequestMapping("/api/v1/content")
@Tag(name = "Content", description = "Reporting inappropriate content")
@SecurityRequirement(name = "Bearer Authentication")
@PreAuthorize("isAuthenticated()")
public class ContentController extends BaseController {

    public record ReportContentRequest(String reason) {}

    @PostMapping("/flags/{type}/{id}")
    @Operation(
            summary = "Report content",
            description =
                    "Reports a user, project or application for moderation (reason: SPAM,"
                            + " INAPPROPRIATE or OFFENSIVE). Repeated reports of the same item by"
                            + " the same user while it is pending are ignored.")
    public ResponseEntity<ApiResponse<Void>> reportContent(
            @Parameter(description = "USER, PROJECT or APPLICATION", example = "PROJECT")
                    @PathVariable
                    String type,
            @Parameter(description = "ID of the reported item") @PathVariable String id,
            @RequestBody(required = false) ReportContentRequest request) {
        return send(new FlagContentCommand(type, id, request == null ? null : request.reason()));
    }
}
