package com.iyte_yazilim.proje_pazari.application.queries.getCurrentUserProfile;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.IRequestHandler;
import com.iyte_yazilim.proje_pazari.application.dtos.UserProfileDTO;
import com.iyte_yazilim.proje_pazari.application.queries.getUserProfile.GetUserProfileQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GetCurrentUserProfileHandler
        implements IRequestHandler<GetCurrentUserProfileQuery, ApiResponse<UserProfileDTO>> {

    private final IRequestHandler<GetUserProfileQuery, ApiResponse<UserProfileDTO>>
            getUserProfileHandler;

    @Override
    public ApiResponse<UserProfileDTO> handle(GetCurrentUserProfileQuery query) {
        // Reuse GetUserProfileHandler; requester == profile owner, so the email is included.
        return getUserProfileHandler.handle(
                new GetUserProfileQuery(query.authenticatedUserId(), query.authenticatedUserId()));
    }
}
