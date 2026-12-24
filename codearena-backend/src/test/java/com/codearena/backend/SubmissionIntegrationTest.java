package com.codearena.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codearena.backend.seed.ProblemCatalogSeeder;
import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.identity.User;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.problem.Problem;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SubmissionIntegrationTest {

    private static final Set<String> TERMINAL =
            Set.of(
                    "ACCEPTED",
                    "WRONG_ANSWER",
                    "COMPILATION_ERROR",
                    "RUNTIME_ERROR",
                    "TIME_LIMIT_EXCEEDED",
                    "MEMORY_LIMIT_EXCEEDED",
                    "INTERNAL_ERROR");

    private static final String CRATE_PAIR_SOLUTION =
            """
            import java.io.BufferedReader;
            import java.io.IOException;
            import java.io.InputStreamReader;
            import java.util.HashMap;
            import java.util.Map;
            import java.util.StringTokenizer;

            public class Solution {
                public static void main(String[] args) throws IOException {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                    StringTokenizer header = new StringTokenizer(reader.readLine());
                    int n = Integer.parseInt(header.nextToken());
                    long target = Long.parseLong(header.nextToken());
                    StringTokenizer weights = new StringTokenizer(reader.readLine());
                    Map<Long, Integer> seen = new HashMap<>();
                    for (int j = 0; j < n; j++) {
                        long w = Long.parseLong(weights.nextToken());
                        long needed = target - w;
                        if (seen.containsKey(needed)) {
                            System.out.println(seen.get(needed) + " " + j);
                            return;
                        }
                        seen.putIfAbsent(w, j);
                    }
                    System.out.println("-1 -1");
                }
            }
            """;

    private static final String CRATE_PAIR_METHOD_ONLY =
            """
            import java.util.HashMap;
            import java.util.Map;

            class Solution {
                public int[] findCratePair(long[] weights, long target) {
                    Map<Long, Integer> seen = new HashMap<>();
                    for (int j = 0; j < weights.length; j++) {
                        long needed = target - weights[j];
                        if (seen.containsKey(needed)) {
                            return new int[]{seen.get(needed), j};
                        }
                        seen.putIfAbsent(weights[j], j);
                    }
                    return new int[]{-1, -1};
                }
            }
            """;

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private ProblemCatalogSeeder seeder;
    @Autowired private ProblemRepositoryPort problemRepository;
    @Autowired private UserRepositoryPort userRepository;
    @Autowired private PasswordHasherPort passwordHasher;
    @Autowired private ClockPort clockPort;

    private Problem cratePair;
    private String learnerAToken;
    private String learnerBToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        seeder.seedCatalog();
        cratePair = problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();
        learnerAToken = seedAndLogin("sub_a_" + suffix(), UserRole.LEARNER);
        learnerBToken = seedAndLogin("sub_b_" + suffix(), UserRole.LEARNER);
        adminToken = seedAndLogin("sub_admin_" + suffix(), UserRole.ADMIN);
    }

    @Test
    void submitsValidSolutionViaJsonAndMultipartAndRedactsHiddenResults() throws Exception {
        long jsonSubId = submitJson(learnerAToken, CRATE_PAIR_SOLUTION);
        JsonNode jsonResult = awaitTerminalResult(jsonSubId, learnerAToken);
        assertAcceptedFiveOfFive(jsonResult);
        assertLearnerRedaction(jsonResult);

        long uploadSubId = submitMultipart(learnerAToken, CRATE_PAIR_SOLUTION);
        JsonNode uploadResult = awaitTerminalResult(uploadSubId, learnerAToken);
        assertAcceptedFiveOfFive(uploadResult);
    }

    @Test
    void acceptsLeetCodeMethodOnlySolutionViaHiddenDriverAndRunsQualityAnalysis() throws Exception {
        long methodSubId = submitJson(learnerAToken, CRATE_PAIR_METHOD_ONLY);
        JsonNode result = awaitTerminalResult(methodSubId, learnerAToken);
        assertAcceptedFiveOfFive(result);

        mockMvc.perform(
                        get(ApiRoutes.SUBMISSIONS + "/" + methodSubId + "/quality")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analyzed").value(true))
                .andExpect(jsonPath("$.qualityScore").isNumber());
    }

    @Test
    void enforcesBolaOwnershipAndAllowsAdminFullInspection() throws Exception {
        long submissionId = submitJson(learnerAToken, CRATE_PAIR_SOLUTION);
        awaitTerminalResult(submissionId, learnerAToken);

        mockMvc.perform(
                        get(ApiRoutes.SUBMISSIONS + "/" + submissionId)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerBToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        get(ApiRoutes.SUBMISSIONS + "/" + submissionId + "/result")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerBToken)))
                .andExpect(status().isForbidden());

        JsonNode adminResult = fetchResultJson(submissionId, adminToken);
        for (JsonNode tc : adminResult.get("testCaseResults")) {
            assertThat(tc.get("input").isNull()).isFalse();
            assertThat(tc.get("expectedOutput").isNull()).isFalse();
        }
    }

    @Test
    void rejectsUnsafeCodeAndEnforcesBucket4jRateLimit() throws Exception {
        String unsafe =
                "public class Solution { public static void main(String[] a) { Runtime.getRuntime(); } }";
        String rateUserToken = seedAndLogin("rate_" + suffix(), UserRole.LEARNER);

        mockMvc.perform(
                        post(ApiRoutes.SUBMISSIONS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(rateUserToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(submissionJson(unsafe)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("UNSAFE_CODE_SUBMISSION"));

        for (int i = 0; i < 4; i++) {
            submitJson(rateUserToken, CRATE_PAIR_SOLUTION);
        }
        mockMvc.perform(
                        post(ApiRoutes.SUBMISSIONS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(rateUserToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(submissionJson(CRATE_PAIR_SOLUTION)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"));
    }

    private long submitJson(String token, String sourceCode) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post(ApiRoutes.SUBMISSIONS)
                                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(submissionJson(sourceCode)))
                        .andExpect(status().isAccepted())
                        .andExpect(jsonPath("$.status").value("QUEUED"))
                        .andReturn();
        return jsonMapper
                .readTree(result.getResponse().getContentAsString())
                .get("submissionId")
                .asLong();
    }

    private long submitMultipart(String token, String sourceCode) throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "Solution.java",
                        MediaType.TEXT_PLAIN_VALUE,
                        sourceCode.getBytes(StandardCharsets.UTF_8));
        MvcResult result =
                mockMvc.perform(
                                multipart(ApiRoutes.SUBMISSIONS_UPLOAD)
                                        .file(file)
                                        .param("problemId", Long.toString(cratePair.id()))
                                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                        .andExpect(status().isAccepted())
                        .andReturn();
        return jsonMapper
                .readTree(result.getResponse().getContentAsString())
                .get("submissionId")
                .asLong();
    }

    private JsonNode awaitTerminalResult(long submissionId, String token) throws Exception {
        for (int attempt = 0; attempt < 150; attempt++) {
            JsonNode node = fetchResultJson(submissionId, token);
            if (TERMINAL.contains(node.get("status").asString())) {
                return node;
            }
            Thread.sleep(100L);
        }
        throw new AssertionError("Submission did not reach terminal state in time");
    }

    private JsonNode fetchResultJson(long submissionId, String token) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get(ApiRoutes.SUBMISSIONS + "/" + submissionId + "/result")
                                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                        .andExpect(status().isOk())
                        .andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private void assertAcceptedFiveOfFive(JsonNode result) {
        assertThat(result.get("status").asString()).isEqualTo("ACCEPTED");
        assertThat(result.get("passedTestCases").asInt()).isEqualTo(5);
        assertThat(result.get("totalTestCases").asInt()).isEqualTo(5);
    }

    private void assertLearnerRedaction(JsonNode result) {
        for (JsonNode tc : result.get("testCaseResults")) {
            String vis = tc.get("visibility").asString();
            boolean isPublic = "SAMPLE".equals(vis) || "PUBLIC".equals(vis);
            assertThat(tc.get("input").isNull()).isEqualTo(!isPublic);
            assertThat(tc.get("expectedOutput").isNull()).isEqualTo(!isPublic);
            assertThat(tc.get("actualOutput").isNull()).isEqualTo(!isPublic);
        }
    }

    private String submissionJson(String sourceCode) {
        return jsonMapper.writeValueAsString(
                java.util.Map.of(
                        "problemId",
                        cratePair.id(),
                        "language",
                        "JAVA",
                        "fileName",
                        "Solution.java",
                        "sourceCode",
                        sourceCode));
    }

    private String seedAndLogin(String username, UserRole role) throws Exception {
        seedUser(username, role);
        String body = "{\"identifier\":\"" + username + "\",\"password\":\"StrongPass1\"}";
        MvcResult result =
                mockMvc.perform(
                                post(ApiRoutes.AUTH_LOGIN)
                                        .header("X-Client-Type", "cli")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isOk())
                        .andReturn();
        return jsonMapper
                .readTree(result.getResponse().getContentAsString())
                .get("accessToken")
                .asString();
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
