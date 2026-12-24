package com.codearena.cli.command;

import com.codearena.cli.command.admin.AdminCommand;
import com.codearena.cli.command.admin.AuthorCommand;
import com.codearena.cli.command.auth.ConfigCommand;
import com.codearena.cli.command.auth.LoginCommand;
import com.codearena.cli.command.auth.LogoutCommand;
import com.codearena.cli.command.auth.RegisterCommand;
import com.codearena.cli.command.auth.WhoamiCommand;
import com.codearena.cli.command.catalog.ProblemDetailCommand;
import com.codearena.cli.command.catalog.ProblemsCommand;
import com.codearena.cli.command.catalog.StarterCommand;
import com.codearena.cli.command.catalog.TopicsCommand;
import com.codearena.cli.command.coach.CoachCommand;
import com.codearena.cli.command.coach.HintCommand;
import com.codearena.cli.command.coach.ReviewCommand;
import com.codearena.cli.command.progress.LeaderboardCommand;
import com.codearena.cli.command.progress.ProgressCommand;
import com.codearena.cli.command.progress.RecommendationsCommand;
import com.codearena.cli.command.submission.QualityCommand;
import com.codearena.cli.command.submission.SubmissionDetailCommand;
import com.codearena.cli.command.submission.SubmissionsCommand;
import com.codearena.cli.command.submission.SubmitCommand;
import com.codearena.cli.shell.ShellCommand;
import java.util.concurrent.Callable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.HelpCommand;

@Command(
        name = "arena",
        mixinStandardHelpOptions = true,
        version = "CodeArena CLI 0.1.0",
        description = "CodeArena interactive REPL and one-shot Java competitive coding CLI.",
        subcommands = {
            HelpCommand.class,
            ShellCommand.class,
            RegisterCommand.class,
            LoginCommand.class,
            LogoutCommand.class,
            WhoamiCommand.class,
            ConfigCommand.class,
            TopicsCommand.class,
            ProblemsCommand.class,
            ProblemDetailCommand.class,
            StarterCommand.class,
            SubmitCommand.class,
            SubmissionsCommand.class,
            SubmissionDetailCommand.class,
            QualityCommand.class,
            CoachCommand.class,
            HintCommand.class,
            ReviewCommand.class,
            ProgressCommand.class,
            RecommendationsCommand.class,
            LeaderboardCommand.class,
            AuthorCommand.class,
            AdminCommand.class
        })
public class ArenaRootCommand implements Callable<Integer> {

    private final CliContext context;

    public ArenaRootCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() {
        new CommandLine(this, new CliCommandFactory(context)).usage(context.io().out());
        return 0;
    }
}
