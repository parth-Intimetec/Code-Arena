package com.codearena.backend.execution;

import com.codearena.domain.exception.RateLimitExceededException;
import com.codearena.domain.port.SubmissionRateLimiterPort;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class Bucket4jSubmissionRateLimiter implements SubmissionRateLimiterPort {

    private final int permitsPerMinute;
    private final ConcurrentMap<Long, Bucket> buckets = new ConcurrentHashMap<>();

    public Bucket4jSubmissionRateLimiter(int permitsPerMinute) {
        this.permitsPerMinute = permitsPerMinute;
    }

    @Override
    public void assertAllowed(long userId) {
        Bucket bucket = buckets.computeIfAbsent(userId, ignored -> createBucket());
        if (!bucket.tryConsume(1)) {
            throw new RateLimitExceededException(
                    "Submission rate limit exceeded (" + permitsPerMinute + " per minute)");
        }
    }

    private Bucket createBucket() {
        Bandwidth limit =
                Bandwidth.builder()
                        .capacity(permitsPerMinute)
                        .refillGreedy(permitsPerMinute, Duration.ofMinutes(1))
                        .build();
        return Bucket.builder().addLimit(limit).build();
    }
}
