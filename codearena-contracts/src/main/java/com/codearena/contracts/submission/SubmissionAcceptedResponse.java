package com.codearena.contracts.submission;

public record SubmissionAcceptedResponse(
        long submissionId, SubmissionStatus status, String message) {}
