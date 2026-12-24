package com.codearena.backend.security;

import com.codearena.backend.security.ProblemDetailWriter.SecurityProblem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final SecurityProblem UNAUTHORIZED_PROBLEM =
            new SecurityProblem(
                    HttpStatus.UNAUTHORIZED,
                    "unauthorized",
                    "Authentication Required",
                    "Valid Bearer JWT access token is required",
                    "UNAUTHORIZED");

    private final JsonMapper jsonMapper;

    public RestAuthenticationEntryPoint(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException)
            throws IOException {
        ProblemDetailWriter.writeProblem(jsonMapper, request, response, UNAUTHORIZED_PROBLEM);
    }
}
