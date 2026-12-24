package com.codearena.domain.port;

public interface SubmissionRateLimiterPort {

    void assertAllowed(long userId);
}
