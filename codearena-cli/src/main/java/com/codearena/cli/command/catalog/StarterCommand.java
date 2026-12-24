package com.codearena.cli.command.catalog;

import com.codearena.cli.command.CliContext;
import com.codearena.contracts.problem.StarterFileResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(name = "starter", description = "Download starter Solution.java file for a problem.")
public class StarterCommand implements Callable<Integer> {

    private final CliContext context;

    @Parameters(index = "0", description = "Problem ID.")
    private long problemId;

    @Option(names = "--out", description = "Destination file path (defaults to Solution.java).")
    private Path outputPath;

    @Option(names = "--force", description = "Overwrite destination file if it already exists.")
    private boolean force;

    public StarterCommand(CliContext context) {
        this.context = context;
    }

    @Override
    public Integer call() throws IOException {
        StarterFileResponse starter = context.apiClient().getStarter(problemId);
        Path target = outputPath == null ? Path.of(starter.fileName()) : outputPath;
        if (Files.exists(target) && !force) {
            throw new IllegalArgumentException(
                    "File already exists: " + target + " (use --force to overwrite)");
        }
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(target, starter.starterCode(), StandardCharsets.UTF_8);
        context.io()
                .out()
                .println(
                        context.io()
                                .renderers()
                                .catalog()
                                .renderStarterSaved(starter.problemId(), starter.slug(), target));
        return 0;
    }
}
