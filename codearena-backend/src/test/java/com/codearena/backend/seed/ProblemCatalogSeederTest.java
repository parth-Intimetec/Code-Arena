package com.codearena.backend.seed;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.codearena.backend.config.DomainWiringConfig.ProblemStores;
import com.codearena.backend.config.SeedProperties;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.problem.ProblemValidationPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.ResourcePatternResolver;
import tools.jackson.databind.json.JsonMapper;

class ProblemCatalogSeederTest {

    @Test
    void skipsReadingSeedFilesWhenCatalogAlreadyHasFullTopicAndProblemCounts() {
        TopicRepositoryPort topicRepo = mock(TopicRepositoryPort.class);
        ProblemRepositoryPort problemRepo = mock(ProblemRepositoryPort.class);
        ResourcePatternResolver resolver = mock(ResourcePatternResolver.class);
        JsonMapper mapper = mock(JsonMapper.class);
        when(topicRepo.count()).thenReturn(10L);
        when(problemRepo.count()).thenReturn(30L);

        ProblemStores stores =
                new ProblemStores(
                        topicRepo,
                        problemRepo,
                        mock(TestCaseRepositoryPort.class),
                        mock(ProblemHintRepositoryPort.class));
        ProblemCatalogSeeder.SeedIo io =
                new ProblemCatalogSeeder.SeedIo(mapper, resolver, mock(ClockPort.class));
        ProblemCatalogSeeder seeder =
                new ProblemCatalogSeeder(
                        new SeedProperties(true), stores, new ProblemValidationPolicy(), io);

        seeder.seedCatalog();

        verifyNoInteractions(resolver, mapper);
    }
}
