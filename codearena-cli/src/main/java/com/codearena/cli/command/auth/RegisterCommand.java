package com.codearena.cli.command.auth;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.identity.RegisterRequest;
import com.codearena.contracts.identity.RegisterResponse;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "register", description = "Register a new CodeArena learner account.")
public class RegisterCommand implements Callable<Integer> {

    private final CliContext context;

    @Option(names = "--username", required = true, description = "Unique username.")
    private String username;

    @Option(names = "--email", required = true, description = "Unique email address.")
    private String email;

    @Option(names = "--password", description = "Password (prompted securely if omitted).")
    private String password;

    public RegisterCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        String resolvedPassword = resolvePassword();
        RegisterResponse response =
                context.apiClient()
                        .register(new RegisterRequest(username, email, resolvedPassword));
        context.io()
                .out()
                .println(
                        "[OK] Registered user '"
                                + response.username()
                                + "' (id="
                                + response.id()
                                + ", role="
                                + response.role()
                                + "). Run 'login' to start a session.");
        return 0;
    }

    private String resolvePassword() {
        if (password != null && !password.isBlank()) {
            return password;
        }
        return context.io().passwordPrompter().promptPassword("Password: ");
    }
}
