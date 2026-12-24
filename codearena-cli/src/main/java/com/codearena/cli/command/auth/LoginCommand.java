package com.codearena.cli.command.auth;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.identity.AuthTokenResponse;
import com.codearena.contracts.identity.LoginRequest;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "login", description = "Sign in and store session tokens locally.")
public class LoginCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(
            names = {"-u", "--identifier", "--username"},
            required = true,
            description = "Username or email.")
    private String identifier;

    @Option(
            names = {"-p", "--password"},
            description = "Password (prompted securely if omitted).")
    private String password;

    public LoginCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        String resolvedPassword = resolvePassword();
        AuthTokenResponse tokens =
                context.apiClient().login(new LoginRequest(identifier, resolvedPassword));
        context.io()
                .out()
                .println(
                        "[OK] Logged in as "
                                + tokens.user().username()
                                + " (role="
                                + tokens.user().role()
                                + ", rating="
                                + tokens.user().rating()
                                + ").");
        return 0;
    }

    private String resolvePassword() {
        if (password != null && !password.isBlank()) {
            return password;
        }
        return context.io().passwordPrompter().promptPassword("Password: ");
    }
}
