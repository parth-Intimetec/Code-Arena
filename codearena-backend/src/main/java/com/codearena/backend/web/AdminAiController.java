package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.learning.AiStatusResponse;
import com.codearena.contracts.learning.UpdateAiStatusRequest;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.learning.AiAdministrationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminAiController {

    private final AiAdministrationService adminService;

    public AdminAiController(AiAdministrationService adminService) {
        this.adminService = adminService;
    }

    @GetMapping(ApiRoutes.ADMIN_AI_STATUS)
    public AiStatusResponse getAiStatus(@AuthenticationPrincipal AuthenticatedActor actor) {
        return LearningDtoMapper.toAiStatus(adminService.getStatus(actor));
    }

    @PatchMapping(ApiRoutes.ADMIN_AI_STATUS)
    public AiStatusResponse updateAiStatus(
            @RequestBody UpdateAiStatusRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        return LearningDtoMapper.toAiStatus(
                adminService.updateKillSwitch(
                        request.enabled(), actor, new RequestContext(httpRequest.getRemoteAddr())));
    }
}
