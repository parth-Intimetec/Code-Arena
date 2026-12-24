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
import java.util.ArrayList;
import java.util.List;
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
class CodeQualityIntegrationTest {

    private static final Set<String> TERMINAL =
            Set.of(
                    "ACCEPTED",
                    "WRONG_ANSWER",
                    "COMPILATION_ERROR",
                    "RUNTIME_ERROR",
                    "TIME_LIMIT_EXCEEDED",
                    "MEMORY_LIMIT_EXCEEDED",
                    "INTERNAL_ERROR");

    private static final String ACCEPTED_WITH_SMELLS =
            """
            import java.io.BufferedReader;
            import java.io.IOException;
            import java.io.InputStreamReader;
            import java.util.StringTokenizer;

            public class Solution {
                public static void main(String[] args) throws IOException {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                    StringTokenizer header = new StringTokenizer(reader.readLine());
                    int count = Integer.parseInt(header.nextToken());
                    long target = Long.parseLong(header.nextToken());
                    StringTokenizer tokens = new StringTokenizer(reader.readLine());
                    long[] weights = new long[count];
                    for (int i = 0; i < count; i++) {
                        weights[i] = Long.parseLong(tokens.nextToken());
                    }
                    int unusedMarker = 42;
                    for (int j = 0; j < count; j++) {
                        for (int i = 0; i < j; i++) {
                            if (weights[i] + weights[j] == target) {
                                System.out.println(i + " " + j);
                                return;
                            }
                        }
                    }
                    System.out.println("-1 -1");
                }
            }
            """;

    private static final String SYNTAX_BROKEN =
            "public class Solution { public static void main(String[] args) { int x = ; } }";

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
    private String authorToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        seeder.seedCatalog();
        cratePair = problemRepository.findBySlugIgnoreCase("warehouse-crate-pair").orElseThrow();
        learnerAToken = seedAndLogin("qa_a_" + suffix(), UserRole.LEARNER);
        learnerBToken = seedAndLogin("qa_b_" + suffix(), UserRole.LEARNER);
        authorToken = seedAndLogin("qa_auth_" + suffix(), UserRole.PROBLEM_AUTHOR);
        adminToken = seedAndLogin("qa_adm_" + suffix(), UserRole.ADMIN);
    }

    @Test
    void seedsNineRulesAndEnforcesAdminRbac() throws Exception {
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_QUALITY_RULES)
                                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9));
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_QUALITY_RULES)
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerAToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_QUALITY_RULES)
                                .header(HttpHeaders.AUTHORIZATION, bearer(authorToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void analyzesAcceptedSubmissionWithFindingsAndEnforcesBola() throws Exception {
        long subId = submitCode(learnerAToken, ACCEPTED_WITH_SMELLS);
        JsonNode result = awaitTerminal(subId, learnerAToken);
        assertThat(result.get("status").asString()).isEqualTo("ACCEPTED");
        assertThat(result.get("passedTestCases").asInt()).isEqualTo(5);

        JsonNode quality = fetchQuality(subId, learnerAToken);
        assertThat(quality.get("analyzed").asBoolean()).isTrue();
        assertThat(quality.get("qualityScore").asInt()).isLessThan(100);
        assertThat(quality.get("advisoryNote").asString()).contains("advisory");
        assertThat(ruleCodes(quality)).contains("UNUSED_LOCAL_VARIABLE", "DEEP_NESTED_LOOP");
        mockMvc.perform(
                        get(ApiRoutes.SUBMISSIONS + "/" + subId + "/quality")
                                .header(HttpHeaders.AUTHORIZATION, bearer(learnerBToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void isolatesSyntaxErrorsAndReturnsUnanalyzedQualityReport() throws Exception {
        long subId = submitCode(learnerAToken, SYNTAX_BROKEN);
        JsonNode result = awaitTerminal(subId, learnerAToken);
        assertThat(result.get("status").asString()).isEqualTo("COMPILATION_ERROR");

        JsonNode quality = fetchQuality(subId, learnerAToken);
        assertThat(quality.get("analyzed").asBoolean()).isFalse();
        assertThat(quality.get("qualityScore").isNull()).isTrue();
        assertThat(quality.get("findings").size()).isZero();
    }

    @Test
    void allowsAdminToDisableRuleAndAuditsChange() throws Exception {
        String ruleCode = "UNUSED_LOCAL_VARIABLE";
        toggleRule(ruleCode, false);
        try {
            long subId = submitCode(learnerAToken, ACCEPTED_WITH_SMELLS);
            JsonNode result = awaitTerminal(subId, learnerAToken);
            assertThat(result.get("status").asString()).isEqualTo("ACCEPTED");
            JsonNode quality = fetchQuality(subId, learnerAToken);
            assertThat(ruleCodes(quality)).doesNotContain(ruleCode);
            assertThat(ruleCodes(quality)).contains("DEEP_NESTED_LOOP");
        } finally {
            toggleRule(ruleCode, true);
        }
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_AUDIT_LOGS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("QUALITY_RULE_UPDATED"));
    }

    private void toggleRule(String ruleCode, boolean enabled) throws Exception {
        String body =
                "{\"defaultSeverity\":\"LOW\",\"penaltyPoints\":5,"
                        + "\"enabled\":"
                        + enabled
                        + ",\"configJson\":\"{}\"}";
        mockMvc.perform(
                        patch(ApiRoutes.ADMIN_QUALITY_RULES + "/" + ruleCode)
                                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(enabled));
    }

    private List<String> ruleCodes(JsonNode quality) {
        List<String> codes = new ArrayList<>();
        for (JsonNode finding : quality.get("findings")) {
            codes.add(finding.get("ruleCode").asString());
        }
        return codes;
    }

    private long submitCode(String token, String sourceCode) throws Exception {
        String body =
                jsonMapper.writeValueAsString(
                        Map.of(
                                "problemId",
                                cratePair.id(),
                                "language",
                                "JAVA",
                                "fileName",
                                "Solution.java",
                                "sourceCode",
                                sourceCode));
        MvcResult res =
                mockMvc.perform(
                                post(ApiRoutes.SUBMISSIONS)
                                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isAccepted())
                        .andReturn();
        return jsonMapper
                .readTree(res.getResponse().getContentAsString())
                .get("submissionId")
                .asLong();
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

    private JsonNode fetchQuality(long submissionId, String token) throws Exception {
        MvcResult res =
                mockMvc.perform(
                                get(ApiRoutes.SUBMISSIONS + "/" + submissionId + "/quality")
                                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                        .andExpect(status().isOk())
                        .andReturn();
        return jsonMapper.readTree(res.getResponse().getContentAsString());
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
