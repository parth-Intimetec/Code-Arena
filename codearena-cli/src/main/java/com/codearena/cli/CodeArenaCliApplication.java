package com.codearena.cli;

import com.codearena.cli.command.ArenaRootCommand;
import com.codearena.cli.command.CliCommandFactory;
import com.codearena.cli.command.CliContext;
import com.codearena.cli.command.CliExceptionHandler;
import com.codearena.cli.shell.ArenaReplShell;
import picocli.CommandLine;

public final class CodeArenaCliApplication {

    private CodeArenaCliApplication() {}

    public static void main(String[] args) {
        CliContext context = CliContext.defaults();
        if (args.length == 0) {
            System.exit(new ArenaReplShell(context).run());
        }
        int exitCode = createCommandLine(context).execute(args);
        context.io().out().flush();
        context.io().err().flush();
        System.exit(exitCode);
    }

    public static CommandLine createCommandLine(CliContext context) {
        CliCommandFactory factory = new CliCommandFactory(context);
        CommandLine commandLine = new CommandLine(new ArenaRootCommand(context), factory);
        commandLine.setOut(context.io().out());
        commandLine.setErr(context.io().err());
        commandLine.setExecutionExceptionHandler(new CliExceptionHandler(context));
        commandLine.setCaseInsensitiveEnumValuesAllowed(true);
        return commandLine;
    }
}
