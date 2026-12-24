package com.codearena.cli.shell;

import com.codearena.cli.CodeArenaCliApplication;
import com.codearena.cli.command.CliContext;
import com.codearena.cli.command.PasswordPrompter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Locale;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.reader.impl.DefaultParser;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.InfoCmp.Capability;
import picocli.CommandLine;
import picocli.shell.jline3.PicocliJLineCompleter;

public class ArenaReplShell {

    private static final String PROMPT = "arena> ";

    private final CliContext context;

    public ArenaReplShell(CliContext context) {
        this.context = context;
    }

    public int run() {
        try (Terminal terminal = TerminalBuilder.builder().system(true).build()) {
            LineReader reader = buildLineReader(terminal);
            CliContext replContext = withReplPrompter(reader, terminal);
            printBanner(replContext.io().out());
            runLoop(terminal, reader, replContext);
            return 0;
        } catch (IOException ex) {
            context.io()
                    .err()
                    .println("[ERROR] Failed to start interactive shell: " + ex.getMessage());
            return 2;
        }
    }

    private LineReader buildLineReader(Terminal terminal) {
        CommandLine template = CodeArenaCliApplication.createCommandLine(context);
        return LineReaderBuilder.builder()
                .terminal(terminal)
                .parser(createParser())
                .completer(new PicocliJLineCompleter(template.getCommandSpec()))
                .variable(LineReader.HISTORY_FILE, context.sessionStore().historyFile())
                .build();
    }

    public static DefaultParser createParser() {
        DefaultParser parser = new DefaultParser();
        parser.setEscapeChars(null);
        return parser;
    }

    private CliContext withReplPrompter(LineReader reader, Terminal terminal) {
        PasswordPrompter masked = prompt -> reader.readLine(prompt, '*');
        PrintWriter out = terminal.writer();
        CliContext.CliIo io = new CliContext.CliIo(out, out, masked, context.io().renderers());
        return new CliContext(context.sessionStore(), context.apiClient(), context.poller(), io);
    }

    public void printBanner(PrintWriter out) {
        out.println("============================================================");
        out.println("CodeArena Interactive Shell");
        out.println("Type 'help' for commands, Tab to complete, 'exit' to quit.");
        out.println("============================================================");
        out.flush();
    }

    private void runLoop(Terminal terminal, LineReader reader, CliContext replContext) {
        while (true) {
            try {
                String line = reader.readLine(PROMPT);
                if (!handleLine(terminal, reader, replContext, line)) {
                    return;
                }
            } catch (UserInterruptException ignored) {
                replContext.io().out().println("^C");
                replContext.io().out().flush();
            } catch (EndOfFileException ignored) {
                replContext.io().out().println("Bye.");
                replContext.io().out().flush();
                return;
            }
        }
    }

    private boolean handleLine(
            Terminal terminal, LineReader reader, CliContext replContext, String line) {
        if (line == null || line.isBlank()) {
            return true;
        }
        List<String> words = reader.getParsedLine().words();
        return dispatchWords(
                replContext,
                words,
                () -> {
                    terminal.puts(Capability.clear_screen);
                    terminal.flush();
                });
    }

    public boolean dispatchWords(CliContext replContext, List<String> words, Runnable clearAction) {
        if (words.isEmpty()) {
            return true;
        }
        String first = words.get(0).toLowerCase(Locale.ROOT);
        if (first.equals("exit") || first.equals("quit")) {
            replContext.io().out().println("Bye.");
            replContext.io().out().flush();
            return false;
        }
        if (first.equals("clear")) {
            clearAction.run();
            return true;
        }
        executeCommand(replContext, words);
        return true;
    }

    private void executeCommand(CliContext replContext, List<String> words) {
        String[] args = words.toArray(String[]::new);
        CommandLine commandLine = CodeArenaCliApplication.createCommandLine(replContext);
        try {
            commandLine.execute(args);
        } catch (VirtualMachineError err) {
            throw err;
        } catch (Throwable ex) {
            String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            replContext.io().err().println("[ERROR] Command failed: " + msg);
        } finally {
            replContext.io().out().flush();
            replContext.io().err().flush();
        }
    }
}
