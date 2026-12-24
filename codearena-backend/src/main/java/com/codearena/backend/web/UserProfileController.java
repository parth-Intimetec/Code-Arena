package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.identity.UserProfileResponse;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.identity.UserManagementService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserProfileController {

    private final UserManagementService userManagementService;

    public UserProfileController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping(ApiRoutes.USERS_ME)
    public UserProfileResponse getOwnProfile(@AuthenticationPrincipal AuthenticatedActor actor) {
        return IdentityDtoMapper.toUserProfile(userManagementService.getOwnProfile(actor));
    }
}
