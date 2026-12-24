package com.codearena.backend.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.problem.Difficulty;
import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.problem.ProblemValidationPolicy;
import com.codearena.domain.problem.UpsertHintCommand;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class SeedPackValidationTest {

    private static final TypeReference<List<TopicSeedRecord>> TOPIC_LIST_TYPE =
            new TypeReference<>() {};
    private static final ParserConfiguration PARSER_CONFIG =
            new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE);

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final PathMatchingResourcePatternResolver resolver =
            new PathMatchingResourcePatternResolver();
    private final ProblemValidationPolicy policy = new ProblemValidationPolicy();

    @TempDir Path compileTempDir;

    @Test
    void validatesAllThirtyProblemsAndCompilesEveryStarterWithDriver() throws IOException {
        List<TopicSeedRecord> topics = loadTopics();
        Set<String> topicCodes = validateTopics(topics);
        Resource[] packs = resolver.getResources("classpath*:seed/problems/*.json");
        List<ProblemSeedRecord> problems = loadAllProblems(packs);

        assertThat(topics).hasSize(10);
        assertThat(packs).hasSize(7);
        assertThat(problems).hasSize(30);
        assertAllProblemsValid(problems, topicCodes);
        assertFullTopicAndDifficultyCoverage(problems, topicCodes);
    }

    private Set<String> validateTopics(List<TopicSeedRecord> topics) {
        Set<String> codes = new HashSet<>();
        for (TopicSeedRecord topic : topics) {
            String normalized = policy.normalizeTopicCode(topic.code());
            assertThat(codes.add(normalized)).as("Duplicate topic code: %s", normalized).isTrue();
            assertThat(topic.name()).isNotBlank();
            assertThat(topic.description()).isNotBlank();
        }
        return codes;
    }

    private void assertAllProblemsValid(List<ProblemSeedRecord> problems, Set<String> topicCodes)
            throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(compiler).as("System javac required for seed validation").isNotNull();
        Set<String> slugs = new HashSet<>();
        for (ProblemSeedRecord problem : problems) {
            String slug = policy.normalizeSlug(problem.slug());
            assertThat(slugs.add(slug)).as("Duplicate slug: %s", slug).isTrue();
            validateProblemDefinition(problem, topicCodes);
            assertStarterAndDriverCompile(compiler, slug, problem);
            validateTestCases(problem);
            validateHints(problem);
        }
    }

    private void assertFullTopicAndDifficultyCoverage(
            List<ProblemSeedRecord> problems, Set<String> topicCodes) {
        Set<String> coveredTopics =
                problems.stream()
                        .flatMap(p -> policy.normalizeTopicCodes(p.topics()).stream())
                        .collect(Collectors.toSet());
        Set<Difficulty> coveredDifficulties =
                problems.stream()
                        .map(ProblemSeedRecord::difficulty)
                        .collect(Collectors.toCollection(() -> EnumSet.noneOf(Difficulty.class)));
        assertThat(coveredTopics).containsAll(topicCodes);
        assertThat(coveredDifficulties).containsAll(EnumSet.allOf(Difficulty.class));
    }

    private void validateProblemDefinition(ProblemSeedRecord problem, Set<String> topicCodes) {
        policy.validateLimits(problem.timeLimitMs(), problem.memoryLimitKb());
        policy.validateConstraints(problem.constraints());
        policy.validateStarterCode(problem.starterCode());
        policy.resolveDifficultyRating(
                problem.difficulty(), Optional.ofNullable(problem.difficultyRating()));
        assertCleanLeetCodeStarter(problem.slug(), problem.starterCode());
        assertThat(problem.driverCode()).as("Driver missing for %s", problem.slug()).isNotBlank();
        assertThat(topicCodes).containsAll(policy.normalizeTopicCodes(problem.topics()));
    }

    private void assertCleanLeetCodeStarter(String slug, String starterCode) {
        assertThat(starterCode)
                .as("Starter for %s must be method-only", slug)
                .doesNotContain("System.in")
                .doesNotContain("BufferedReader")
                .doesNotContain("Scanner")
                .doesNotContain("main(");
        ParseResult<CompilationUnit> parsed = new JavaParser(PARSER_CONFIG).parse(starterCode);
        assertThat(parsed.isSuccessful())
                .as("Starter code failed JavaParser for %s: %s", slug, parsed.getProblems())
                .isTrue();
    }

    private void assertStarterAndDriverCompile(
            JavaCompiler compiler, String slug, ProblemSeedRecord problem) throws IOException {
        Path problemDir = Files.createDirectory(compileTempDir.resolve(slug));
        Path solutionFile = problemDir.resolve("Solution.java");
        Path driverFile = problemDir.resolve("Main.java");
        Files.writeString(solutionFile, problem.starterCode(), StandardCharsets.UTF_8);
        Files.writeString(driverFile, problem.driverCode(), StandardCharsets.UTF_8);
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        int status =
                compiler.run(
                        null,
                        null,
                        stderr,
                        "-encoding",
                        "UTF-8",
                        "-d",
                        problemDir.toString(),
                        solutionFile.toString(),
                        driverFile.toString());
        assertThat(status)
                .as("javac failed for %s: %s", slug, stderr.toString(StandardCharsets.UTF_8))
                .isZero();
    }

    private void validateTestCases(ProblemSeedRecord problem) {
        Set<Integer> orders = new HashSet<>();
        for (TestCaseSeedRecord tc : problem.testCases()) {
            policy.validateSortOrder(tc.sortOrder());
            assertThat(orders.add(tc.sortOrder())).isTrue();
            assertThat(tc.input()).isNotBlank();
            assertThat(tc.expectedOutput()).isNotBlank();
        }
        Map<TestCaseVisibility, Long> counts =
                problem.testCases().stream()
                        .collect(
                                Collectors.groupingBy(
                                        TestCaseSeedRecord::visibility, Collectors.counting()));
        assertThat(counts.getOrDefault(TestCaseVisibility.SAMPLE, 0L)).isGreaterThanOrEqualTo(1L);
        assertThat(counts.getOrDefault(TestCaseVisibility.PUBLIC, 0L)).isGreaterThanOrEqualTo(1L);
        assertThat(counts.getOrDefault(TestCaseVisibility.HIDDEN, 0L)).isGreaterThanOrEqualTo(2L);
        assertThat(counts.getOrDefault(TestCaseVisibility.EDGE, 0L)).isGreaterThanOrEqualTo(1L);
    }

    private void validateHints(ProblemSeedRecord problem) {
        List<UpsertHintCommand> commands =
                problem.hints().stream()
                        .map(h -> new UpsertHintCommand(h.hintLevel(), h.contentMd()))
                        .toList();
        policy.validateHintBatch(commands);
        assertThat(problem.hints())
                .extracting(HintSeedRecord::hintLevel)
                .containsExactly(1, 2, 3, 4);
        for (HintSeedRecord hint : problem.hints()) {
            if (hint.hintLevel() <= 3) {
                assertThat(hint.contentMd())
                        .doesNotContain("```")
                        .doesNotContain("public class")
                        .doesNotContain("public static void")
                        .doesNotContain("System.out.println");
            }
        }
    }

    private List<TopicSeedRecord> loadTopics() throws IOException {
        Resource resource = resolver.getResource("classpath:seed/topics.json");
        try (InputStream stream = resource.getInputStream()) {
            return jsonMapper.readValue(stream, TOPIC_LIST_TYPE);
        }
    }

    private List<ProblemSeedRecord> loadAllProblems(Resource[] packs) throws IOException {
        List<ProblemSeedRecord> result = new ArrayList<>();
        for (Resource packResource : packs) {
            try (InputStream stream = packResource.getInputStream()) {
                result.addAll(jsonMapper.readValue(stream, ProblemSeedPack.class).problems());
            }
        }
        return result;
    }
}
