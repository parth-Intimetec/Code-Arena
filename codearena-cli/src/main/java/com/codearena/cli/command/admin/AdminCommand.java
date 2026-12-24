package com.codearena.cli.command.admin;

import picocli.CommandLine.Command;

@Command(
        name = "admin",
        description = "Administrator commands (requires ADMIN role).",
        subcommands = {
            AdminRulesCommand.class,
            AdminRuleUpdateCommand.class,
            AdminAiStatusCommand.class,
            AdminAiToggleCommand.class
        })
public class AdminCommand {}
