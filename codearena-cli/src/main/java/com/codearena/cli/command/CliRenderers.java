package com.codearena.cli.command;

import com.codearena.cli.format.CatalogRenderer;
import com.codearena.cli.format.LearningRenderer;
import com.codearena.cli.format.SubmissionRenderer;

public record CliRenderers(
        CatalogRenderer catalog, SubmissionRenderer submission, LearningRenderer learning) {

    public static CliRenderers defaults() {
        return new CliRenderers(
                new CatalogRenderer(), new SubmissionRenderer(), new LearningRenderer());
    }
}
