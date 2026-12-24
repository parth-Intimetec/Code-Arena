package com.codearena.cli.command.auth;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.identity.UserProfileResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "whoami", description = "Show the currently authenticated user profile.")
public class WhoamiCommand implements Callable<Integer> {

    private final CliContext context;

    public WhoamiCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        UserProfileResponse profile = context.apiClient().whoami();
        context.io()
                .out()
                .println(
                        profile.username()
                                + " <"
                                + profile.email()
                                + "> | role="
                                + profile.role()
                                + " | status="
                                + profile.status()
                                + " | rating="
                                + profile.rating());
        return 0;
    }
}
