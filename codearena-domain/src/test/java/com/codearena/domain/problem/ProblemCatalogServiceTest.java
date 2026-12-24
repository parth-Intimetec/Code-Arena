package com.codearena.domain.problem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.problem.ComparisonPolicy;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.problem.ProblemTestFakes.FixedRandom;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryProblemRepository;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryTestCaseRepository;
import com.codearena.domain.problem.ProblemTestFakes.InMemoryTopicRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProblemCatalogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");
    private static final String STARTER =
            "public class Solution { public static void main(String[] args) {} }";

    private InMemoryTopicRepository topics;
    private InMemoryProblemRepository problems;
    private InMemoryTestCaseRepository testCases;
    private FixedRandom random;
    private ProblemCatalogService catalogService;
    private Problem easyProblem;
    private Problem hardProblem;

    @BeforeEach
    void setUp() {
        topics = new InMemoryTopicRepository();
        problems = new InMemoryProblemRepository();
        testCases = new InMemoryTestCaseRepository();
        random = new FixedRandom(0);
        catalogService =
                new ProblemCatalogService(
                        new ProblemCatalogDependencies(topics, problems, testCases, random));
        seedFixtures();
    }

    @Test
    void filtersActiveProblemsByDifficultyTopicAndSearch() {
        // Given
        ProblemFilter diffFilter =
                ProblemFilter.activeOnly(
                        Optional.of(Difficulty.EASY), Optional.empty(), Optional.empty());
        ProblemFilter topicFilter =
                ProblemFilter.activeOnly(Optional.empty(), Optional.of("graphs"), Optional.empty());
        ProblemFilter queryFilter =
                ProblemFilter.activeOnly(Optional.empty(), Optional.empty(), Optional.of("crate"));

        // When
        PageSlice<Problem> easyPage =
                catalogService.browseActiveProblems(diffFilter, new PageRequest(0, 10));
        PageSlice<Problem> graphPage =
                catalogService.browseActiveProblems(topicFilter, new PageRequest(0, 10));
        PageSlice<Problem> searchPage =
                catalogService.browseActiveProblems(queryFilter, new PageRequest(0, 10));

        // Then
        assertThat(easyPage.items()).extracting(Problem::slug).containsExactly("warehouse-crate");
        assertThat(graphPage.items()).extracting(Problem::slug).containsExactly("rack-hops");
        assertThat(searchPage.items()).extracting(Problem::slug).containsExactly("warehouse-crate");
    }

    @Test
    void exposesOnlySampleTestCasesInProblemDetail() {
        // Given
        testCases.save(
                new TestCase(0L, easyProblem.id(), TestCaseVisibility.SAMPLE, "s", "1", 1, true));
        testCases.save(
                new TestCase(0L, easyProblem.id(), TestCaseVisibility.PUBLIC, "p", "2", 2, true));
        testCases.save(
                new TestCase(0L, easyProblem.id(), TestCaseVisibility.HIDDEN, "h", "3", 3, true));
        testCases.save(
                new TestCase(0L, easyProblem.id(), TestCaseVisibility.EDGE, "e", "4", 4, true));

        // When
        ProblemDetail detail = catalogService.getActiveProblemDetail(easyProblem.id());

        // Then
        assertThat(detail.sampleTestCases())
                .extracting(TestCase::visibility)
                .containsExactly(TestCaseVisibility.SAMPLE);
        assertThat(detail.sampleTestCases()).extracting(TestCase::input).containsExactly("s");
    }

    @Test
    void hidesDeactivatedProblemFromDetailAndStarterEndpoints() {
        // Given
        problems.save(easyProblem.deactivate(NOW));

        // When / Then
        assertThatThrownBy(() -> catalogService.getActiveProblemDetail(easyProblem.id()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> catalogService.getStarterFile(easyProblem.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void selectsRandomProblemDeterministicallyAndReturnsStarterFile() {
        // Given
        random.setNextValue(1);
        ProblemFilter allActive =
                ProblemFilter.activeOnly(Optional.empty(), Optional.empty(), Optional.empty());

        // When
        ProblemDetail selected = catalogService.getRandomActiveProblem(allActive);
        StarterFile starter = catalogService.getStarterFile(hardProblem.id());

        // Then
        assertThat(selected.problem().slug()).isEqualTo("rack-hops");
        assertThat(starter.fileName()).isEqualTo("Solution.java");
        assertThat(starter.starterCode()).contains("public class Solution");
    }

    private void seedFixtures() {
        Topic arrays = topics.save(new Topic(0L, "arrays", "Arrays", "Indexed sequences"));
        Topic graphs = topics.save(new Topic(0L, "graphs", "Graphs", "Network routing"));
        easyProblem = saveProblem("warehouse-crate", "Warehouse Crate", Difficulty.EASY, arrays);
        hardProblem = saveProblem("rack-hops", "Rack Hops", Difficulty.HARD, graphs);
        Problem inactive =
                saveProblem("retired-task", "Retired Task", Difficulty.EASY, arrays)
                        .deactivate(NOW);
        problems.save(inactive);
    }

    private Problem saveProblem(String slug, String title, Difficulty diff, Topic topic) {
        return problems.save(
                new Problem(
                        0L,
                        slug,
                        title,
                        diff,
                        1000,
                        "desc",
                        List.of("1 <= n <= 10"),
                        STARTER,
                        2000,
                        262_144,
                        ComparisonPolicy.TRIMMED_LINES,
                        true,
                        Optional.empty(),
                        List.of(topic),
                        NOW,
                        NOW,
                        Optional.empty()));
    }
}
