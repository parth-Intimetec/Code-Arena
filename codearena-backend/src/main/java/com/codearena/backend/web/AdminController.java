package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.audit.AuditLogResponse;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.identity.AdminUserSummaryResponse;
import com.codearena.contracts.identity.UpdateUserRoleRequest;
import com.codearena.contracts.identity.UpdateUserStatusRequest;
import com.codearena.contracts.identity.UserProfileResponse;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.identity.RoleUpdateCommand;
import com.codearena.domain.identity.StatusUpdateCommand;
import com.codearena.domain.identity.User;
import com.codearena.domain.identity.UserManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserManagementService userManagementService;

    public AdminController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping(ApiRoutes.ADMIN_USERS)
    public PageResponse<AdminUserSummaryResponse> listUsers(
            @AuthenticationPrincipal AuthenticatedActor actor, AdminUserSearchParams query) {
        PageSlice<User> slice =
                userManagementService.listUsers(actor, query.toFilter(), query.toPageRequest());
        return IdentityDtoMapper.toPageResponse(slice, IdentityDtoMapper::toAdminUserSummary);
    }

    @PatchMapping(ApiRoutes.ADMIN_USERS + "/{userId}/role")
    @Transactional
    public UserProfileResponse updateRole(
            @PathVariable long userId,
            @Valid @RequestBody UpdateUserRoleRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        RoleUpdateCommand command = new RoleUpdateCommand(userId, request.role());
        User updated =
                userManagementService.updateUserRole(
                        command, actor, new RequestContext(httpRequest.getRemoteAddr()));
        return IdentityDtoMapper.toUserProfile(updated);
    }

    @PatchMapping(ApiRoutes.ADMIN_USERS + "/{userId}/status")
    @Transactional
    public UserProfileResponse updateStatus(
            @PathVariable long userId,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        StatusUpdateCommand command = new StatusUpdateCommand(userId, request.status());
        User updated =
                userManagementService.updateUserStatus(
                        command, actor, new RequestContext(httpRequest.getRemoteAddr()));
        return IdentityDtoMapper.toUserProfile(updated);
    }

    @GetMapping(ApiRoutes.ADMIN_AUDIT_LOGS)
    public PageResponse<AuditLogResponse> listAuditLogs(
            @AuthenticationPrincipal AuthenticatedActor actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageSlice<AuditEvent> slice =
                userManagementService.listAuditLogs(actor, new PageRequest(page, size));
        return IdentityDtoMapper.toPageResponse(slice, IdentityDtoMapper::toAuditLogResponse);
    }
}
