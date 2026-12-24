package com.codearena.cli.command.admin;

import picocli.CommandLine.Command;

@Command(
        name = "author",
        description = "Problem author commands (requires PROBLEM_AUTHOR or ADMIN).",
        subcommands = {DeactivateProblemCommand.class, ActivateProblemCommand.class})
public class AuthorCommand {}
