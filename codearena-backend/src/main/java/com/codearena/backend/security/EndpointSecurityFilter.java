package com.codearena.backend.security;

import com.codearena.backend.config.SecurityProperties;
import com.codearena.backend.security.ProblemDetailWriter.SecurityProblem;
import com.codearena.contracts.ApiRoutes;
import com.codearena.domain.identity.AuthenticatedActor;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EndpointSecurityFilter extends OncePerRequestFilter {

    private static final Set<String> UNSAFE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final Set<String> AUTH_PATHS =
            Set.of(ApiRoutes.AUTH_LOGIN, ApiRoutes.AUTH_REGISTER, ApiRoutes.AUTH_REFRESH);

    private final SecurityProperties securityProperties;
    private final JsonMapper jsonMapper;
    private final ConcurrentMap<String, Bucket> authBuckets = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Bucket> aiBuckets = new ConcurrentHashMap<>();

    public EndpointSecurityFilter(SecurityProperties securityProperties, JsonMapper jsonMapper) {
        this.securityProperties = securityProperties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (isCrossOriginCookieMutation(request)) {
            writeForbidden(request, response);
            return;
        }
        if (isRateLimited(request)) {
            writeTooManyRequests(request, response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isCrossOriginCookieMutation(HttpServletRequest request) {
        if (!UNSAFE_METHODS.contains(request.getMethod())) {
            return false;
        }
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || origin.isBlank() || hasBearerHeader(request)) {
            return false;
        }
        return hasAuthCookie(request) && !originMatchesRequest(origin, request);
    }

    private boolean hasBearerHeader(HttpServletRequest request) {
        String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
        return auth != null && auth.startsWith("Bearer ");
    }

    private boolean hasAuthCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            String name = cookie.getName();
            if (AuthCookieService.ACCESS_COOKIE_NAME.equals(name)
                    || AuthCookieService.REFRESH_COOKIE_NAME.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private boolean originMatchesRequest(String origin, HttpServletRequest request) {
        try {
            URI uri = URI.create(origin.trim());
            int originPort = defaultPort(uri.getScheme(), uri.getPort());
            int requestPort = defaultPort(request.getScheme(), request.getServerPort());
            return uri.getScheme() != null
                    && uri.getHost() != null
                    && uri.getScheme().equalsIgnoreCase(request.getScheme())
                    && uri.getHost().equalsIgnoreCase(request.getServerName())
                    && originPort == requestPort;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private int defaultPort(String scheme, int port) {
        if (port > 0) {
            return port;
        }
        return "https".equalsIgnoreCase(scheme) ? 443 : 80;
    }

    private boolean isRateLimited(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (AUTH_PATHS.contains(path)) {
            return !consume(
                    authBuckets,
                    "ip:" + request.getRemoteAddr(),
                    securityProperties.authRateLimitPerMinute());
        }
        if (isAiEndpoint(path)) {
            return !consume(
                    aiBuckets, aiBucketKey(request), securityProperties.aiRateLimitPerMinute());
        }
        return false;
    }

    private boolean isAiEndpoint(String path) {
        return path.endsWith("/coach") || path.endsWith("/hints") || path.endsWith("/ai-review");
    }

    private String aiBucketKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedActor actor) {
            return "user:" + actor.userId();
        }
        return "ip:" + request.getRemoteAddr();
    }

    private boolean consume(ConcurrentMap<String, Bucket> map, String key, int permitsPerMinute) {
        int safePermits = Math.max(1, permitsPerMinute);
        Bucket bucket = map.computeIfAbsent(key, ignored -> createBucket(safePermits));
        return bucket.tryConsume(1);
    }

    private Bucket createBucket(int permitsPerMinute) {
        Bandwidth limit =
                Bandwidth.builder()
                        .capacity(permitsPerMinute)
                        .refillGreedy(permitsPerMinute, Duration.ofMinutes(1))
                        .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private void writeForbidden(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        SecurityProblem problem =
                new SecurityProblem(
                        HttpStatus.FORBIDDEN,
                        "forbidden",
                        "Cross-Origin Blocked",
                        "Cross-origin cookie-authenticated mutations are not permitted",
                        "CROSS_ORIGIN_FORBIDDEN");
        ProblemDetailWriter.writeProblem(jsonMapper, request, response, problem);
    }

    private void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        SecurityProblem problem =
                new SecurityProblem(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "rate-limit-exceeded",
                        "Rate Limit Exceeded",
                        "Too many requests. Please wait a moment and try again.",
                        "RATE_LIMIT_EXCEEDED");
        ProblemDetailWriter.writeProblem(jsonMapper, request, response, problem);
    }
}
