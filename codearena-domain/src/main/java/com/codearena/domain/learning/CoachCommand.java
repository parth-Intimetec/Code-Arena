package com.codearena.domain.learning;

import com.codearena.contracts.learning.CoachMode;
import java.util.Optional;

public record CoachCommand(
        CoachMode mode, Optional<String> userMessage, Optional<Integer> hintLevel) {}
