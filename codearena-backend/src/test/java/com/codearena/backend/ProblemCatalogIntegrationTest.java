package com.codearena.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codearena.backend.seed.ProblemCatalogSeeder;
import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.contracts.problem.TestCaseVisibility;
import com.codearena.domain.identity.User;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.TestCaseRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.TestCase;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProblemCatalogIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private ProblemCatalogSeeder seeder;
    @Autowired private TopicRepositoryPort topicRepository;
    @Autowired private ProblemRepositoryPort problemRepository;
    @Autowired private TestCaseRepositoryPort testCaseRepository;
    @Autowired private ProblemHintRepositoryPort hintRepository;
    @Autowired private UserRepositoryPort userRepository;
    @Autowired private PasswordHasherPort passwordHasher;
    @Autowired private ClockPort clockPort;

    private String learnerToken;
    private String authorToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        seeder.seedCatalog();
        learnerToken = seedAndLogin("learner_" + suffix(), UserRole.LEARNER);
        authorToken = seedAndLogin("author_" + suffix(), UserRole.PROBLEM_AUTHOR);
        adminToken = seedAndLogin("admin_" + suffix(), UserRole.ADMIN);
    }

    private static final List<String> SEEDED_TOPICS =
            List.of(
                    "arrays",
                    "hashmap",
                    "strings",
                    "sliding_window",
                    "two_pointers",
                    "binary_search",
                    "trees",
                    "graphs",
                    "dynamic_programming",
                    "heaps");

    @Test
    void runsSeederIdempotentlyAcrossRepeatedInvocations() {
        int topicCountBefore = topicRepository.findAllOrderByCode().size();
        int problemCountBefore = activeProblemCount();

        seeder.seedCatalog();
        Problem cratePair =
                problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();

        assertThat(topicRepository.findAllOrderByCode())
                .hasSize(topicCountBefore)
                .extracting(t -> t.code())
                .containsAll(SEEDED_TOPICS);
        assertThat(problemCountBefore).isGreaterThanOrEqualTo(30);
        assertThat(activeProblemCount()).isEqualTo(problemCountBefore);
        assertThat(problemRepository.findBySlugIgnoreCase("telemetry-unique-burst")).isPresent();
        assertThat(problemRepository.findBySlugIgnoreCase("datacenter-rack-hops")).isPresent();
        assertThat(testCaseRepository.findByProblemIdOrderBySortOrder(cratePair.id())).hasSize(5);
        assertThat(hintRepository.findByProblemIdOrderByHintLevel(cratePair.id())).hasSize(4);
    }

    private int activeProblemCount() {
        return problemRepository
                .findMatchingIds(
                        com.codearena.domain.problem.ProblemFilter.activeOnly(
                                java.util.Optional.empty(),
                                java.util.Optional.empty(),
                                java.util.Optional.empty()))
                .size();
    }

    @Test
    void enforcesRbacAcrossGuestLearnerAuthorAndAdmin() throws Exception {
        Problem cratePair =
                problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();
        assertGuestUnauthorized(cratePair.id());
        assertLearnerForbiddenOnAuthorAndAdmin();
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_USERS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        get(ApiRoutes.AUTHOR_PROBLEMS + "/" + cratePair.id() + "/test-cases")
                                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void redactsHiddenAndEdgeTestCasesFromLearnerResponses() throws Exception {
        Problem problem =
                problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();
        List<TestCase> allCases = testCaseRepository.findByProblemIdOrderBySortOrder(problem.id());
        List<TestCase> sensitive =
                allCases.stream()
                        .filter(tc ->
                                tc.visibility() == TestCaseVisibility.HIDDEN
                                        || tc.visibility() == TestCaseVisibility.EDGE)
                        .toList();

        String detailJson =
                mockMvc.perform(
                                get(ApiRoutes.PROBLEMS + "/" + problem.id())
                                        .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.sampleTestCases.length()").value(1))
                        .andExpect(jsonPath("$.sampleTestCases[0].visibility").value("SAMPLE"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertSensitiveAbsent(detailJson, sensitive);
        assertAuthorSeesAllTestCases(problem.id());
    }

    @Test
    void supportsFullAuthoringLifecycleSoftDeactivationAndConflictMapping() throws Exception {
        String topicCode = "custom_" + suffix();
        createTopic(topicCode, "Custom Topic").andExpect(status().isCreated());
        createTopic(topicCode, "Duplicate Topic")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));

        String slug = "signal-gate-" + suffix();
        long problemId = createProblemAndGetId(slug, topicCode);
        verifyUpdateAndTestCaseAndHintAuthoring(problemId, topicCode);
        verifyDeactivateAndReactivateVisibility(problemId);
    }

    @Test
    void filtersCatalogReturnsStarterAndRandomProblem() throws Exception {
        mockMvc.perform(
                        get(ApiRoutes.PROBLEMS)
                                .param("difficulty", "MEDIUM")
                                .param("topic", "sliding_window")
                                .param("q", "telemetry")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("telemetry-unique-burst"));
        Problem burst =
                problemRepository.findBySlugIgnoreCase("telemetry-unique-burst").orElseThrow();
        mockMvc.perform(
                        get(ApiRoutes.PROBLEMS + "/" + burst.id() + "/starter")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("Solution.java"));
        mockMvc.perform(
                        get(ApiRoutes.PROBLEMS_RANDOM)
                                .param("difficulty", "HARD")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.difficulty").value("HARD"))
                .andExpect(jsonPath("$.sampleTestCases.length()").value(1));
    }

    private void assertGuestUnauthorized(long problemId) throws Exception {
        mockMvc.perform(get(ApiRoutes.TOPICS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.PROBLEMS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.PROBLEMS_RANDOM)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.PROBLEMS + "/" + problemId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.PROBLEMS + "/" + problemId + "/starter"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(
                        post(ApiRoutes.AUTHOR_TOPICS)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private void assertLearnerForbiddenOnAuthorAndAdmin() throws Exception {
        mockMvc.perform(
                        post(ApiRoutes.AUTHOR_TOPICS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"code\":\"new_topic\",\"name\":\"N\",\"description\":\"D\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_USERS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isForbidden());
    }

    private void assertSensitiveAbsent(String json, List<TestCase> sensitive) {
        assertThat(json).doesNotContain("HIDDEN").doesNotContain("EDGE");
        for (TestCase tc : sensitive) {
            assertThat(json).doesNotContain(tc.input().trim());
        }
    }

    private void assertAuthorSeesAllTestCases(long problemId) throws Exception {
        mockMvc.perform(
                        get(ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/test-cases")
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));
    }

    private org.springframework.test.web.servlet.ResultActions createTopic(String code, String name)
            throws Exception {
        String body =
                "{\"code\":\"" + code + "\",\"name\":\"" + name + "\",\"description\":\"Desc\"}";
        return mockMvc.perform(
                post(ApiRoutes.AUTHOR_TOPICS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
    }

    private long createProblemAndGetId(String slug, String topicCode) throws Exception {
        String body = problemPayload(slug, "Signal Gate", topicCode, true);
        MvcResult result =
                mockMvc.perform(
                                post(ApiRoutes.AUTHOR_PROBLEMS)
                                        .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.difficultyRating").value(1000))
                        .andReturn();
        mockMvc.perform(
                        post(ApiRoutes.AUTHOR_PROBLEMS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isConflict());
        return jsonMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void verifyUpdateAndTestCaseAndHintAuthoring(long problemId, String topicCode)
            throws Exception {
        String updateBody = problemPayload("ignored", "Signal Gate v2", topicCode, false);
        mockMvc.perform(
                        put(ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId)
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Signal Gate v2"));
        assertThat(problemRepository.findById(problemId).orElseThrow().driverCode())
                .contains("public class Main { public static void main(String[] args) {} }");
        verifyAddTestCaseAndHints(problemId);
    }

    private void verifyAddTestCaseAndHints(long problemId) throws Exception {
        String tcBody =
                "{\"visibility\":\"SAMPLE\",\"input\":\"1\",\"expectedOutput\":\"1\",\"sortOrder\":1}";
        mockMvc.perform(
                        post(ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/test-cases")
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(tcBody))
                .andExpect(status().isCreated());
        String hintsBody =
                "[{\"hintLevel\":1,\"contentMd\":\"Think\"},{\"hintLevel\":2,\"contentMd\":\"Trace\"}]";
        mockMvc.perform(
                        put(ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/hints")
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(hintsBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    private void verifyDeactivateAndReactivateVisibility(long problemId) throws Exception {
        mockMvc.perform(
                        patch(ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/deactivate")
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(
                        get(ApiRoutes.PROBLEMS + "/" + problemId)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isNotFound());
        mockMvc.perform(
                        patch(ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/activate")
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(
                        get(ApiRoutes.PROBLEMS + "/" + problemId)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isOk());
    }

    private String problemPayload(
            String slug, String title, String topicCode, boolean includeSlug) {
        String slugField = includeSlug ? "\"slug\":\"" + slug + "\"," : "";
        return "{"
                + slugField
                + "\"title\":\""
                + title
                + "\",\"difficulty\":\"EASY\","
                + "\"descriptionMd\":\"Original description.\","
                + "\"constraints\":[\"1 <= n <= 100\"],"
                + "\"starterCode\":\"class Solution { int f() { return 1; } }\","
                + "\"driverCode\":\"public class Main { public static void main(String[] args) {} }\","
                + "\"timeLimitMs\":2000,\"memoryLimitKb\":262144,"
                + "\"comparisonPolicy\":\"TRIMMED_LINES\","
                + "\"topicCodes\":[\""
                + topicCode
                + "\"]}";
    }

    private String seedAndLogin(String username, UserRole role) throws Exception {
        seedUser(username, role);
        String loginBody = "{\"identifier\":\"" + username + "\",\"password\":\"StrongPass1\"}";
        MvcResult result =
                mockMvc.perform(
                                post(ApiRoutes.AUTH_LOGIN)
                                        .header("X-Client-Type", "cli")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(loginBody))
                        .andExpect(status().isOk())
                        .andReturn();
        JsonNode node = jsonMapper.readTree(result.getResponse().getContentAsString());
        return node.get("accessToken").asString();
    }

    private void seedUser(String username, UserRole role) {
        Instant now = clockPort.now();
        userRepository.save(
                new User(
                        0L,
                        username,
                        username + "@example.com",
                        passwordHasher.hash("StrongPass1"),
                        role,
                        UserStatus.ACTIVE,
                        User.DEFAULT_RATING,
                        now,
                        now));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
