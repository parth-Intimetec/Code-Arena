package com.codearena.domain.port;

import com.codearena.domain.submission.ExecutionOutcome;
import com.codearena.domain.submission.ExecutionRequest;

public interface CodeExecutionPort {

    ExecutionOutcome execute(ExecutionRequest request);
}
