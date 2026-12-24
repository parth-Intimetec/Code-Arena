package com.codearena.cli.command.auth;

import com.codearena.cli.command.CliContext;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "config", description = "View or update CodeArena CLI configuration.")
public class ConfigCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(names = "--url", description = "Backend base URL (e.g. http://localhost:8080).")
    private String baseUrl;

    public ConfigCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        if (baseUrl != null && !baseUrl.isBlank()) {
            context.sessionStore().updateBaseUrl(baseUrl);
            context.io()
                    .out()
                    .println("[OK] Backend URL set to " + context.sessionStore().load().baseUrl());
            return 0;
        }
        context.io().out().println("Backend URL: " + context.sessionStore().load().baseUrl());
        context.io().out().println("Session file: " + context.sessionStore().sessionFile());
        return 0;
    }
}
