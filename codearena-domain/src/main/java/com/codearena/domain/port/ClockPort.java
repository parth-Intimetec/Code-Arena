package com.codearena.domain.port;

import java.time.Instant;

public interface ClockPort {

    Instant now();
}
