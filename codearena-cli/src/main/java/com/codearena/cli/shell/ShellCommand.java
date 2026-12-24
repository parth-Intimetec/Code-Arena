package com.codearena.cli.shell;

import com.codearena.cli.command.CliContext;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "shell", description = "Launch the interactive arena> REPL shell.")
public class ShellCommand implements Callable<Integer> {

    private final CliContext context;

    public ShellCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        return new ArenaReplShell(context).run();
    }
}
