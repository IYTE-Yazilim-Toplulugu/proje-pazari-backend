package com.iyte_yazilim.proje_pazari.application.queries.getUserProfile;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.IRequest;
import com.iyte_yazilim.proje_pazari.application.dtos.UserProfileDTO;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Query to get user profile by user ID")
public record GetUserProfileQuery(
        @Schema(
                        description = "User ID to retrieve profile for",
                        requiredMode = Schema.RequiredMode.REQUIRED)
                String userId,
        @Schema(
                        description =
                                "Authenticated requester's user ID (null for anonymous requests);"
                                        + " the email is returned only when it matches userId")
                String requesterUserId)
        implements IRequest<ApiResponse<UserProfileDTO>> {

    /** Public/anonymous lookup: no requester, so the profile email stays hidden. */
    public GetUserProfileQuery(String userId) {
        this(userId, null);
    }
}
