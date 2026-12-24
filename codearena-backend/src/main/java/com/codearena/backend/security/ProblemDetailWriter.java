package com.codearena.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.json.JsonMapper;

final class ProblemDetailWriter {

    private static final String PROBLEM_TYPE_BASE = "https://codearena.local/errors/";

    private ProblemDetailWriter() {}

    static void writeProblem(
            JsonMapper jsonMapper,
            HttpServletRequest request,
            HttpServletResponse response,
            SecurityProblem problem)
            throws IOException {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(problem.status(), problem.detail());
        detail.setType(URI.create(PROBLEM_TYPE_BASE + problem.slug()));
        detail.setTitle(problem.title());
        detail.setInstance(URI.create(request.getRequestURI()));
        detail.setProperty("errorCode", problem.errorCode());
        detail.setProperty("timestamp", Instant.now().toString());
        response.setStatus(problem.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), detail);
    }

    record SecurityProblem(
            HttpStatus status, String slug, String title, String detail, String errorCode) {}
}
