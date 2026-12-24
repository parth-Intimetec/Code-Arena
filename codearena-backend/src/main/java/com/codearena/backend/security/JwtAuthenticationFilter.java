package com.codearena.backend.security;

import com.codearena.domain.exception.InvalidTokenException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.identity.TokenClaims;
import com.codearena.domain.port.TokenProviderPort;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenProviderPort tokenProvider;

    public JwtAuthenticationFilter(TokenProviderPort tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Optional<String> token = extractToken(request);
        if (token.isPresent()) {
            authenticate(token.get());
        }
        filterChain.doFilter(request, response);
    }

    private Optional<String> extractToken(HttpServletRequest request) {
        Optional<String> cookieToken = extractAccessCookie(request);
        if (cookieToken.isPresent()) {
            return cookieToken;
        }
        return extractBearerToken(request);
    }

    private Optional<String> extractAccessCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (AuthCookieService.ACCESS_COOKIE_NAME.equals(cookie.getName())) {
                return nonBlankValue(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private Optional<String> extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        return nonBlankValue(header.substring(BEARER_PREFIX.length()));
    }

    private Optional<String> nonBlankValue(String rawValue) {
        if (rawValue == null) {
            return Optional.empty();
        }
        String value = rawValue.trim();
        return value.isEmpty() ? Optional.empty() : Optional.of(value);
    }

    private void authenticate(String rawToken) {
        try {
            TokenClaims claims = tokenProvider.parseAccessToken(rawToken);
            AuthenticatedActor actor =
                    new AuthenticatedActor(claims.userId(), claims.username(), claims.role());
            SimpleGrantedAuthority authority =
                    new SimpleGrantedAuthority("ROLE_" + claims.role().name());
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(actor, null, List.of(authority));
            SecurityContextHolder.getContext().setAuthentication(auth);
        } catch (InvalidTokenException ignored) {
            SecurityContextHolder.clearContext();
        }
    }
}
