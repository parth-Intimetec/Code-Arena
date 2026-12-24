package com.codearena.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.backend.config.SecurityProperties;
import jakarta.servlet.http.Cookie;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class EndpointSecurityFilterTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void blocksCrossOriginCookieAuthenticatedMutations() throws Exception {
        EndpointSecurityFilter filter =
                new EndpointSecurityFilter(new SecurityProperties(false, 20, 20), jsonMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/submissions");
        request.setScheme("http");
        request.setServerName("localhost");
        request.setServerPort(8080);
        request.addHeader(HttpHeaders.ORIGIN, "https://evil.example.com");
        request.setCookies(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, "jwt-cookie"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicInteger passed = new AtomicInteger();

        filter.doFilter(request, response, (req, res) -> passed.incrementAndGet());

        assertThat(passed.get()).isZero();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("CROSS_ORIGIN_FORBIDDEN");
    }

    @Test
    void allowsSameOriginCookieMutation() throws Exception {
        EndpointSecurityFilter filter =
                new EndpointSecurityFilter(new SecurityProperties(false, 20, 20), jsonMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/submissions");
        request.setScheme("http");
        request.setServerName("localhost");
        request.setServerPort(8080);
        request.addHeader(HttpHeaders.ORIGIN, "http://localhost:8080");
        request.setCookies(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, "jwt-cookie"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicInteger passed = new AtomicInteger();

        filter.doFilter(request, response, (req, res) -> passed.incrementAndGet());

        assertThat(passed.get()).isEqualTo(1);
    }

    @Test
    void rateLimitsAuthAndAiEndpointsWith429() throws Exception {
        EndpointSecurityFilter filter =
                new EndpointSecurityFilter(new SecurityProperties(false, 2, 1), jsonMapper);
        assertThat(invoke(filter, "POST", "/api/auth/login")).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/login")).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/auth/login")).isEqualTo(429);
        assertThat(invoke(filter, "POST", "/api/problems/1/coach")).isEqualTo(200);
        assertThat(invoke(filter, "POST", "/api/problems/1/coach")).isEqualTo(429);
    }

    private int invoke(EndpointSecurityFilter filter, String method, String path) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        req.setRemoteAddr("10.0.0.9");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, (r, s) -> res.setStatus(200));
        return res.getStatus();
    }
}
