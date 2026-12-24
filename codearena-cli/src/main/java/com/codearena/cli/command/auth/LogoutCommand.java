package com.codearena.cli.command.auth;

import com.codearena.cli.command.CliContext;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "logout", description = "Revoke refresh token and clear local session.")
public class LogoutCommand implements Callable<Integer> {

    private final CliContext context;

    public LogoutCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        context.apiClient().logout();
        context.io().out().println("[OK] Logged out and cleared local session tokens.");
        return 0;
    }
}
