package com.codearena.cli.command;

import com.codearena.cli.client.CliApiException;
import picocli.CommandLine;
import picocli.CommandLine.IExecutionExceptionHandler;
import picocli.CommandLine.ParseResult;

public class CliExceptionHandler implements IExecutionExceptionHandler {

    private final CliContext context;

    public CliExceptionHandler(CliContext context) {
        this.context = context;
    }

    @Override
    public int handleExecutionException(
            Exception ex, CommandLine commandLine, ParseResult parseResult) {
        if (ex instanceof CliApiException apiEx) {
            context.printErr(context.learningRenderer().renderError(apiEx));
            return apiEx.isAuthOrNetworkError() ? 3 : 1;
        }
        String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
        context.printErr("[ERROR] " + message);
        return 2;
    }
}
