package com.codearena.execution.sandbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

final class BoundedStreamCapture {

    private static final int BUFFER_SIZE = 4096;

    private BoundedStreamCapture() {}

    static CompletableFuture<CaptureResult> captureAsync(InputStream stream, int maxBytes) {
        CompletableFuture<CaptureResult> future = new CompletableFuture<>();
        Thread.ofVirtual().start(() -> future.complete(readBounded(stream, maxBytes)));
        return future;
    }

    private static CaptureResult readBounded(InputStream stream, int maxBytes) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(maxBytes, BUFFER_SIZE));
        byte[] buffer = new byte[BUFFER_SIZE];
        boolean truncated = false;
        try {
            int read;
            while ((read = stream.read(buffer)) != -1) {
                int remaining = maxBytes - out.size();
                if (remaining > 0) {
                    out.write(buffer, 0, Math.min(read, remaining));
                }
                if (read > remaining) {
                    truncated = true;
                }
            }
        } catch (IOException ignored) {
            truncated = true;
        }
        String text = out.toString(StandardCharsets.UTF_8);
        return new CaptureResult(text, truncated);
    }

    record CaptureResult(String text, boolean truncated) {}
}
