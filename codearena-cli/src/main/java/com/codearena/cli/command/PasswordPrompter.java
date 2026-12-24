package com.codearena.cli.command;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public interface PasswordPrompter {

    String promptPassword(String prompt);

    static PasswordPrompter systemDefault() {
        return prompt -> {
            Console console = System.console();
            if (console != null) {
                char[] chars = console.readPassword("%s", prompt);
                return chars == null ? "" : new String(chars);
            }
            System.out.print(prompt);
            System.out.flush();
            return readLineFallback();
        };
    }

    private static String readLineFallback() {
        try {
            BufferedReader reader =
                    new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line = reader.readLine();
            return line == null ? "" : line;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read password input", ex);
        }
    }
}
