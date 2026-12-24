package com.codearena.cli.command;

import java.lang.reflect.Constructor;
import picocli.CommandLine;
import picocli.CommandLine.IFactory;

public class CliCommandFactory implements IFactory {

    private final CliContext context;
    private final IFactory fallback = CommandLine.defaultFactory();

    public CliCommandFactory(CliContext context) {
        this.context = context;
    }

    @Override
    public <K> K create(Class<K> cls) throws Exception {
        try {
            Constructor<K> ctor = cls.getDeclaredConstructor(CliContext.class);
            ctor.setAccessible(true);
            return ctor.newInstance(context);
        } catch (NoSuchMethodException ignored) {
            return fallback.create(cls);
        }
    }
}
