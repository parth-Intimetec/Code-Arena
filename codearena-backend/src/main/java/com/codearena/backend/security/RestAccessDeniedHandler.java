package com.codearena.backend.security;

import com.codearena.backend.security.ProblemDetailWriter.SecurityProblem;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private static final SecurityProblem FORBIDDEN_PROBLEM =
            new SecurityProblem(
                    HttpStatus.FORBIDDEN,
                    "forbidden",
                    "Access Denied",
                    "You do not have permission to access this resource",
                    "FORBIDDEN");

    private final JsonMapper jsonMapper;

    public RestAccessDeniedHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException)
            throws IOException {
        ProblemDetailWriter.writeProblem(jsonMapper, request, response, FORBIDDEN_PROBLEM);
    }
}
