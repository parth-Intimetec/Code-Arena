package com.codearena.domain.learning;

import java.util.Optional;

public record NextHintCommand(int currentHintLevel, Optional<String> userAttemptSummary) {}
