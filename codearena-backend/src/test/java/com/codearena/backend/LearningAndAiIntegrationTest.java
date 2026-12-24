package com.codearena.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import java.time.Instant;
import java.util.Map;
import java.util.Set;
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
class LearningAndAiIntegrationTest {

    private static final Set<String> TERMINAL =
            Set.of(
                    "ACCEPTED",
                    "WRONG_ANSWER",
                    "COMPILATION_ERROR",
                    "RUNTIME_ERROR",
                    "TIME_LIMIT_EXCEEDED",
                    "MEMORY_LIMIT_EXCEEDED",
                    "INTERNAL_ERROR");

    private static final String WRONG_SOLUTION =
            "public class Solution { public static void main(String[] args) {"
                    + " System.out.println(\"-1 -1\"); } }";

    private static final String CLEAN_ACCEPTED_SOLUTION =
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
                    int count = Integer.parseInt(header.nextToken());
                    long target = Long.parseLong(header.nextToken());
                    StringTokenizer weights = new StringTokenizer(reader.readLine());
                    Map<Long, Integer> seen = new HashMap<>();
                    for (int j = 0; j < count; j++) {
                        long weight = Long.parseLong(weights.nextToken());
                        long needed = target - weight;
                        if (seen.containsKey(needed)) {
                            System.out.println(seen.get(needed) + " " + j);
                            return;
                        }
                        seen.putIfAbsent(weight, j);
                    }
                    System.out.println("-1 -1");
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
    private String learnerToken;
    private String otherLearnerToken;
    private String authorToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        seeder.seedCatalog();
        cratePair = problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();
        learnerToken = seedAndLogin("elo_a_" + suffix(), UserRole.LEARNER);
        otherLearnerToken = seedAndLogin("elo_b_" + suffix(), UserRole.LEARNER);
        authorToken = seedAndLogin("elo_auth_" + suffix(), UserRole.PROBLEM_AUTHOR);
        adminToken = seedAndLogin("elo_adm_" + suffix(), UserRole.ADMIN);
    }

    @Test
    void executesFullCoachRecommendationEloAntiInflationAndReviewJourney() throws Exception {
        verifyFallbackHints();
        submitAndAwait(learnerToken, WRONG_SOLUTION, "WRONG_ANSWER");
        submitAndAwait(learnerToken, WRONG_SOLUTION, "WRONG_ANSWER");
        verifyRecommendationsContainArraysAndHashmap();

        long firstAcId = submitAndAwait(learnerToken, CLEAN_ACCEPTED_SOLUTION, "ACCEPTED");
        int ratingAfterFirstAc = awaitRatingAbove(1200);
        assertThat(ratingAfterFirstAc).isGreaterThan(1200);

        submitAndAwait(learnerToken, CLEAN_ACCEPTED_SOLUTION, "ACCEPTED");
        Thread.sleep(250L);
        assertThat(fetchOwnProgressRating()).isEqualTo(ratingAfterFirstAc);
        verifyLeaderboardAndReviewBola(firstAcId);
    }

    @Test
    void enforcesAdminAiKillSwitchRbacAndRecordsAuditLog() throws Exception {
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_AI_STATUS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        patch(ApiRoutes.ADMIN_AI_STATUS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"enabled\":false}"))
                .andExpect(status().isForbidden());
        toggleAiKillSwitch(false);
        try {
            mockMvc.perform(
                            get(ApiRoutes.ADMIN_AUDIT_LOGS)
                                    .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[0].action").value("AI_KILL_SWITCH_UPDATED"));
        } finally {
            toggleAiKillSwitch(true);
        }
    }

    private void verifyFallbackHints() throws Exception {
        postHint(0).andExpect(jsonPath("$.hintLevel").value(1));
        postHint(1)
                .andExpect(jsonPath("$.hintLevel").value(2))
                .andExpect(jsonPath("$.source").value("FALLBACK_DETERMINISTIC"));
    }

    private org.springframework.test.web.servlet.ResultActions postHint(int currentLevel)
            throws Exception {
        String body =
                "{\"currentHintLevel\":" + currentLevel + ",\"userAttemptSummary\":\"stuck\"}";
        return mockMvc.perform(
                        post(ApiRoutes.PROBLEMS + "/" + cratePair.id() + "/hints")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk());
    }

    private void verifyRecommendationsContainArraysAndHashmap() throws Exception {
        String body =
                mockMvc.perform(
                                get(ApiRoutes.USERS_ME_RECOMMENDATIONS)
                                        .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(body).contains("\"arrays\"").contains("\"hashmap\"");
    }

    private void verifyLeaderboardAndReviewBola(long submissionId) throws Exception {
        mockMvc.perform(
                        get(ApiRoutes.LEADERBOARD)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
        mockMvc.perform(
                        post(ApiRoutes.SUBMISSIONS + "/" + submissionId + "/ai-review")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK_DETERMINISTIC"))
                .andExpect(
                        jsonPath("$.summary")
                                .value(org.hamcrest.Matchers.containsString("ACCEPTED")));
        mockMvc.perform(
                        post(ApiRoutes.SUBMISSIONS + "/" + submissionId + "/ai-review")
                                .header(HttpHeaders.AUTHORIZATION, bearer(otherLearnerToken)))
                .andExpect(status().isForbidden());
    }

    private void toggleAiKillSwitch(boolean enabled) throws Exception {
        mockMvc.perform(
                        patch(ApiRoutes.ADMIN_AI_STATUS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"enabled\":" + enabled + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(enabled));
    }

    private int awaitRatingAbove(int baseline) throws Exception {
        int current = baseline;
        for (int attempt = 0; attempt < 30; attempt++) {
            current = fetchOwnProgressRating();
            if (current > baseline) {
                return current;
            }
            Thread.sleep(100L);
        }
        return current;
    }

    private int fetchOwnProgressRating() throws Exception {
        MvcResult res =
                mockMvc.perform(
                                get(ApiRoutes.USERS_ME_PROGRESS)
                                        .header(HttpHeaders.AUTHORIZATION, bearer(learnerToken)))
                        .andExpect(status().isOk())
                        .andReturn();
        return jsonMapper
                .readTree(res.getResponse().getContentAsString())
                .get("currentRating")
                .asInt();
    }

    private long submitAndAwait(String token, String code, String expectedStatus) throws Exception {
        String body = submissionBody(code);
        MvcResult submitRes =
                mockMvc.perform(
                                post(ApiRoutes.SUBMISSIONS)
                                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isAccepted())
                        .andReturn();
        long subId =
                jsonMapper
                        .readTree(submitRes.getResponse().getContentAsString())
                        .get("submissionId")
                        .asLong();
        JsonNode result = awaitTerminal(subId, token);
        assertThat(result.get("status").asString()).isEqualTo(expectedStatus);
        return subId;
    }

    private String submissionBody(String code) {
        return jsonMapper.writeValueAsString(
                Map.of(
                        "problemId",
                        cratePair.id(),
                        "language",
                        "JAVA",
                        "fileName",
                        "Solution.java",
                        "sourceCode",
                        code));
    }

    private JsonNode awaitTerminal(long submissionId, String token) throws Exception {
        for (int attempt = 0; attempt < 150; attempt++) {
            MvcResult res =
                    mockMvc.perform(
                                    get(ApiRoutes.SUBMISSIONS + "/" + submissionId + "/result")
                                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                            .andExpect(status().isOk())
                            .andReturn();
            JsonNode node = jsonMapper.readTree(res.getResponse().getContentAsString());
            if (TERMINAL.contains(node.get("status").asString())) {
                return node;
            }
            Thread.sleep(100L);
        }
        throw new AssertionError("Submission did not complete in time");
    }

    private String seedAndLogin(String username, UserRole role) throws Exception {
        seedUser(username, role);
        String body = "{\"identifier\":\"" + username + "\",\"password\":\"StrongPass1\"}";
        MvcResult res =
                mockMvc.perform(
                                post(ApiRoutes.AUTH_LOGIN)
                                        .header("X-Client-Type", "cli")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isOk())
                        .andReturn();
        return jsonMapper
                .readTree(res.getResponse().getContentAsString())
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
