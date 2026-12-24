package com.codearena.backend.web;

import com.codearena.backend.security.AuthCookieService;
import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.identity.LoginRequest;
import com.codearena.contracts.identity.RegisterRequest;
import com.codearena.contracts.identity.RegisterResponse;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.InvalidTokenException;
import com.codearena.domain.identity.AuthService;
import com.codearena.domain.identity.AuthSession;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.identity.LoginCommand;
import com.codearena.domain.identity.RegisterUserCommand;
import com.codearena.domain.identity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService authCookieService;

    public AuthController(AuthService authService, AuthCookieService authCookieService) {
        this.authService = authService;
        this.authCookieService = authCookieService;
    }

    @PostMapping(ApiRoutes.AUTH_REGISTER)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public RegisterResponse register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        authCookieService.applyNoStoreHeaders(httpResponse);
        RequestContext context = new RequestContext(httpRequest.getRemoteAddr());
        RegisterUserCommand command =
                new RegisterUserCommand(request.username(), request.email(), request.password());
        User user = authService.register(command, context);
        attachBrowserSessionOnRegister(
                user, request.password(), new HttpPair(httpRequest, httpResponse));
        return IdentityDtoMapper.toRegisterResponse(user);
    }

    @PostMapping(ApiRoutes.AUTH_LOGIN)
    public Object login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        authCookieService.applyNoStoreHeaders(httpResponse);
        LoginCommand command = new LoginCommand(request.identifier(), request.password());
        AuthSession session =
                authService.login(command, new RequestContext(httpRequest.getRemoteAddr()));
        return buildSessionResponse(session, new HttpPair(httpRequest, httpResponse));
    }

    @PostMapping(ApiRoutes.AUTH_REFRESH)
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public Object refresh(
            @Valid @RequestBody(required = false) OptionalRefreshTokenBody request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        authCookieService.applyNoStoreHeaders(httpResponse);
        String rawToken =
                resolveRefreshToken(request, httpRequest)
                        .orElseThrow(() -> new InvalidTokenException("Refresh token is required"));
        AuthSession session =
                authService.refresh(rawToken, new RequestContext(httpRequest.getRemoteAddr()));
        return buildSessionResponse(session, new HttpPair(httpRequest, httpResponse));
    }

    @PostMapping(ApiRoutes.AUTH_LOGOUT)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @Valid @RequestBody(required = false) OptionalRefreshTokenBody request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        authCookieService.applyNoStoreHeaders(httpResponse);
        Optional<String> rawToken = resolveRefreshToken(request, httpRequest);
        if (rawToken.isPresent()) {
            authService.logout(
                    rawToken.get(), actor, new RequestContext(httpRequest.getRemoteAddr()));
        }
        authCookieService.clearSessionCookies(httpResponse);
    }

    private void attachBrowserSessionOnRegister(User user, String password, HttpPair pair) {
        if (authCookieService.isCliClient(pair.request())) {
            return;
        }
        AuthSession session =
                authService.login(
                        new LoginCommand(user.username(), password),
                        new RequestContext(pair.request().getRemoteAddr()));
        authCookieService.attachSessionCookies(pair.response(), session);
    }

    private Object buildSessionResponse(AuthSession session, HttpPair pair) {
        if (authCookieService.isCliClient(pair.request())) {
            return IdentityDtoMapper.toAuthTokenResponse(session);
        }
        authCookieService.attachSessionCookies(pair.response(), session);
        return IdentityDtoMapper.toCookieAuthResponse(session);
    }

    private Optional<String> resolveRefreshToken(
            OptionalRefreshTokenBody request, HttpServletRequest httpRequest) {
        if (request != null
                && request.refreshToken() != null
                && !request.refreshToken().isBlank()) {
            return Optional.of(request.refreshToken().trim());
        }
        return authCookieService.extractCookie(httpRequest, AuthCookieService.REFRESH_COOKIE_NAME);
    }

    record OptionalRefreshTokenBody(
            @Size(max = 512, message = "Refresh token exceeds maximum length")
                    String refreshToken) {}

    private record HttpPair(HttpServletRequest request, HttpServletResponse response) {}
}
