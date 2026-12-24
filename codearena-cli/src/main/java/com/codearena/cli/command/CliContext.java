package com.codearena.cli.command;

import com.codearena.cli.client.CodeArenaApiClient;
import com.codearena.cli.format.CatalogRenderer;
import com.codearena.cli.format.LearningRenderer;
import com.codearena.cli.format.SubmissionRenderer;
import com.codearena.cli.session.SessionStore;
import java.io.PrintWriter;

public record CliContext(
        SessionStore sessionStore,
        CodeArenaApiClient apiClient,
        SubmissionPoller poller,
        CliIo io) {

    public void printOut(String text) {
        io.out().println(text);
        io.out().flush();
    }

    public void printErr(String text) {
        io.err().println(text);
        io.err().flush();
    }

    public CatalogRenderer catalogRenderer() {
        return io.renderers().catalog();
    }

    public SubmissionRenderer submissionRenderer() {
        return io.renderers().submission();
    }

    public LearningRenderer learningRenderer() {
        return io.renderers().learning();
    }

    public static CliContext defaults() {
        SessionStore store = new SessionStore();
        CodeArenaApiClient client = new CodeArenaApiClient(store);
        SubmissionPoller poller = new SubmissionPoller(client);
        CliIo io =
                new CliIo(
                        new PrintWriter(System.out, true),
                        new PrintWriter(System.err, true),
                        PasswordPrompter.systemDefault(),
                        CliRenderers.defaults());
        return new CliContext(store, client, poller, io);
    }

    public record CliIo(
            PrintWriter out,
            PrintWriter err,
            PasswordPrompter passwordPrompter,
            CliRenderers renderers) {}
}
