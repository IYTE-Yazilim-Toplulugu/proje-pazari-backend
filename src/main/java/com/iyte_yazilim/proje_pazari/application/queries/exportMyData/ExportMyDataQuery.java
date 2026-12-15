package com.iyte_yazilim.proje_pazari.application.queries.exportMyData;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.IRequest;
import com.iyte_yazilim.proje_pazari.application.dtos.UserDataExportDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Query to export the authenticated user's own data (KVKK)")
public record ExportMyDataQuery(
        @Schema(
                        description = "User ID of the requesting user",
                        requiredMode = Schema.RequiredMode.REQUIRED)
                @NotBlank(message = "User ID is required")
                String userId)
        implements IRequest<ApiResponse<UserDataExportDTO>> {}
