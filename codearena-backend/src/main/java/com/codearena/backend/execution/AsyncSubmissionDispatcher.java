package com.codearena.backend.execution;

import com.codearena.domain.exception.RateLimitExceededException;
import com.codearena.domain.port.SubmissionDispatcherPort;
import com.codearena.domain.submission.SubmissionEvaluationService;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class AsyncSubmissionDispatcher implements SubmissionDispatcherPort {

    private final SubmissionEvaluationService evaluationService;
    private final ThreadPoolExecutor executor;

    public AsyncSubmissionDispatcher(
            SubmissionEvaluationService evaluationService, PoolSpec poolSpec) {
        this.evaluationService = evaluationService;
        this.executor =
                new ThreadPoolExecutor(
                        poolSpec.coreThreads(),
                        poolSpec.maxThreads(),
                        30L,
                        TimeUnit.SECONDS,
                        new ArrayBlockingQueue<>(poolSpec.queueCapacity()),
                        daemonThreadFactory(),
                        new ThreadPoolExecutor.AbortPolicy());
    }

    @Override
    public void dispatch(long submissionId) {
        try {
            executor.execute(() -> evaluationService.evaluate(submissionId));
        } catch (RejectedExecutionException ex) {
            throw new RateLimitExceededException(
                    "Execution queue is currently full; please retry shortly");
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }

    private ThreadFactory daemonThreadFactory() {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable, "submission-worker-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
    }

    public record PoolSpec(int coreThreads, int maxThreads, int queueCapacity) {}
}
