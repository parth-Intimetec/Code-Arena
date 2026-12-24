package com.codearena.backend.web;

import com.codearena.contracts.audit.AuditLogResponse;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.identity.AdminUserSummaryResponse;
import com.codearena.contracts.identity.AuthTokenResponse;
import com.codearena.contracts.identity.RegisterResponse;
import com.codearena.contracts.identity.UserProfileResponse;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.identity.AuthSession;
import com.codearena.domain.identity.User;
import java.util.List;
import java.util.function.Function;

final class IdentityDtoMapper {

    private static final String TOKEN_TYPE_BEARER = "Bearer";
    private static final String TOKEN_TYPE_COOKIE = "Cookie";

    private IdentityDtoMapper() {}

    static RegisterResponse toRegisterResponse(User user) {
        return new RegisterResponse(
                user.id(),
                user.username(),
                user.email(),
                user.role(),
                user.status(),
                user.rating(),
                user.createdAt());
    }

    static UserProfileResponse toUserProfile(User user) {
        return new UserProfileResponse(
                user.id(),
                user.username(),
                user.email(),
                user.role(),
                user.status(),
                user.rating(),
                user.createdAt(),
                user.updatedAt());
    }

    static AdminUserSummaryResponse toAdminUserSummary(User user) {
        return new AdminUserSummaryResponse(
                user.id(),
                user.username(),
                user.email(),
                user.role(),
                user.rating(),
                user.createdAt());
    }

    static AuthTokenResponse toAuthTokenResponse(AuthSession session) {
        return new AuthTokenResponse(
                session.accessToken(),
                session.refreshToken(),
                TOKEN_TYPE_BEARER,
                session.accessTokenExpiresInSeconds(),
                toUserProfile(session.user()));
    }

    static CookieAuthSessionResponse toCookieAuthResponse(AuthSession session) {
        return new CookieAuthSessionResponse(
                TOKEN_TYPE_COOKIE,
                session.accessTokenExpiresInSeconds(),
                toUserProfile(session.user()));
    }

    static AuditLogResponse toAuditLogResponse(AuditEvent event) {
        return new AuditLogResponse(
                event.id(),
                event.actorUserId().orElse(null),
                event.actorRole().orElse(null),
                event.action(),
                event.resourceType(),
                event.resourceId(),
                event.metadataJson(),
                event.ipAddress(),
                event.createdAt());
    }

    static <S, T> PageResponse<T> toPageResponse(PageSlice<S> slice, Function<S, T> mapper) {
        List<T> items = slice.items().stream().map(mapper).toList();
        return new PageResponse<>(
                items, slice.page(), slice.size(), slice.totalElements(), slice.totalPages());
    }
}
