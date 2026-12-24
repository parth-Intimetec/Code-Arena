package com.codearena.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codearena.backend.security.AuthCookieService;
import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.identity.User;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.UserRepositoryPort;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
class IdentitySecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private UserRepositoryPort userRepository;
    @Autowired private PasswordHasherPort passwordHasher;
    @Autowired private ClockPort clockPort;

    @Value("${codearena.security.jwt.secret}")
    private String jwtSecret;

    @Value("${codearena.security.jwt.issuer}")
    private String jwtIssuer;

    @Test
    void healthEndpointIsAccessibleToGuests() throws Exception {
        mockMvc.perform(get(ApiRoutes.HEALTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.databaseMode").value("h2-mysql-test"));
    }

    @Test
    void executesFullRegisterLoginProfileRefreshReuseAndLogoutLifecycle() throws Exception {
        String username = "learner_" + uniqueSuffix();
        register(username, username + "@example.com", "StrongPass1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("LEARNER"))
                .andExpect(jsonPath("$.rating").value(1200));

        JsonNode login = loginJson(username, "StrongPass1");
        String accessToken = login.get("accessToken").asString();
        mockMvc.perform(
                        get(ApiRoutes.USERS_ME)
                                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));

        verifyRefreshRotationAndReuseRevocation(login.get("refreshToken").asString());
        verifyLogoutRevokesRefreshToken(username);
    }

    @Test
    void enforcesRbacAndRejectsTamperedOrExpiredTokens() throws Exception {
        User admin = seedUser("admin_" + uniqueSuffix(), UserRole.ADMIN);
        String adminToken =
                loginJson(admin.username(), "StrongPass1").get("accessToken").asString();
        String authorToken = seedAndLogin("author_" + uniqueSuffix(), UserRole.PROBLEM_AUTHOR);
        String learnerName = "user_" + uniqueSuffix();
        User learner = seedUser(learnerName, UserRole.LEARNER);
        String learnerToken = loginJson(learnerName, "StrongPass1").get("accessToken").asString();

        assertUnauthenticatedAndInvalidTokensRejected(learner, learnerToken);
        assertAdminForbidden(learnerToken, learner.id());
        assertAdminForbidden(authorToken, learner.id());
        assertAdminRoleStatusAndAuditWorkflow(adminToken, admin.id(), learnerName, learner.id());
    }

    private void verifyRefreshRotationAndReuseRevocation(String firstRefresh) throws Exception {
        JsonNode rotated = refreshJson(firstRefresh);
        String secondRefresh = rotated.get("refreshToken").asString();
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);
        performRefresh(firstRefresh).andExpect(status().isUnauthorized());
        performRefresh(secondRefresh).andExpect(status().isUnauthorized());
    }

    private void verifyLogoutRevokesRefreshToken(String username) throws Exception {
        JsonNode freshLogin = loginJson(username, "StrongPass1");
        String freshAccess = freshLogin.get("accessToken").asString();
        String freshRefresh = freshLogin.get("refreshToken").asString();
        mockMvc.perform(
                        post(ApiRoutes.AUTH_LOGOUT)
                                .header(HttpHeaders.AUTHORIZATION, bearer(freshAccess))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"refreshToken\":\"" + freshRefresh + "\"}"))
                .andExpect(status().isNoContent());
        performRefresh(freshRefresh).andExpect(status().isUnauthorized());
    }

    private void assertUnauthenticatedAndInvalidTokensRejected(User learner, String learnerToken)
            throws Exception {
        mockMvc.perform(get(ApiRoutes.USERS_ME)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiRoutes.ADMIN_USERS)).andExpect(status().isUnauthorized());
        mockMvc.perform(
                        get(ApiRoutes.USERS_ME)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(learnerToken + "tampered")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(
                        get(ApiRoutes.USERS_ME)
                                .header(HttpHeaders.AUTHORIZATION, bearer(expiredJwt(learner))))
                .andExpect(status().isUnauthorized());
    }

    private void assertAdminRoleStatusAndAuditWorkflow(
            String adminToken, long adminId, String learnerName, long learnerId) throws Exception {
        assertAdminUserSearchAndSelfDemotion(adminToken, adminId, learnerName);
        patchAsAdmin(adminToken, learnerId + "/role", "{\"role\":\"PROBLEM_AUTHOR\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PROBLEM_AUTHOR"));
        patchAsAdmin(adminToken, learnerId + "/status", "{\"status\":\"SUSPENDED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
        performLogin(learnerName, "StrongPass1").andExpect(status().isForbidden());
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_AUDIT_LOGS)
                                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.items[0].action").value("USER_STATUS_UPDATED"));
    }

    private void assertAdminUserSearchAndSelfDemotion(
            String adminToken, long adminId, String learnerName) throws Exception {
        String usersJson =
                mockMvc.perform(
                                get(ApiRoutes.ADMIN_USERS
                                                + "?search="
                                                + learnerName
                                                + "&role=LEARNER")
                                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.items[0].username").value(learnerName))
                        .andExpect(jsonPath("$.items[0].eloRating").value(1200))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(usersJson).doesNotContain("passwordHash").doesNotContain("refreshToken");
        patchAsAdmin(adminToken, adminId + "/role", "{\"role\":\"LEARNER\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("You cannot change your own role"));
    }

    private org.springframework.test.web.servlet.ResultActions patchAsAdmin(
            String adminToken, String suffix, String body) throws Exception {
        return mockMvc.perform(
                patch(ApiRoutes.ADMIN_USERS + "/" + suffix)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void returnsProblemDetailForValidationAndDuplicateErrorsWithoutStackTrace() throws Exception {
        String body = "{\"username\":\"a\",\"email\":\"not-an-email\",\"password\":\"weak\"}";
        String badResponse =
                mockMvc.perform(
                                post(ApiRoutes.AUTH_REGISTER)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.errorCode").value("REQUEST_VALIDATION_FAILED"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        assertThat(badResponse).doesNotContain("Exception").doesNotContain("stackTrace");

        String name = "dup_" + uniqueSuffix();
        String email = name + "@example.com";
        register(name, email, "StrongPass1").andExpect(status().isCreated());
        register(name, email, "StrongPass1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_USER"));
    }

    private void assertAdminForbidden(String token, long targetUserId) throws Exception {
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_USERS)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        patch(ApiRoutes.ADMIN_USERS + "/" + targetUserId + "/role")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        get(ApiRoutes.ADMIN_AUDIT_LOGS)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.ResultActions register(
            String username, String email, String password) throws Exception {
        String json =
                "{\"username\":\""
                        + username
                        + "\",\"email\":\""
                        + email
                        + "\",\"password\":\""
                        + password
                        + "\"}";
        return mockMvc.perform(
                post(ApiRoutes.AUTH_REGISTER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json));
    }

    @Test
    void authenticatesBrowserViaHttpOnlyCookiesWithZeroTokensInJson() throws Exception {
        String username = "cookie_" + uniqueSuffix();
        String loginBody = "{\"identifier\":\"" + username + "\",\"password\":\"StrongPass1\"}";
        seedUser(username, UserRole.LEARNER);
        MvcResult loginResult = performBrowserLogin(loginBody);
        Cookie accessCookie = loginResult.getResponse().getCookie("codearena_access");
        Cookie refreshCookie = loginResult.getResponse().getCookie("codearena_refresh");
        assertCookieSessionValid(loginResult, accessCookie, refreshCookie);
        verifyCookieProfileRefreshAndLogout(username, accessCookie, refreshCookie);
    }

    private MvcResult performBrowserLogin(String loginBody) throws Exception {
        return mockMvc.perform(
                        post(ApiRoutes.AUTH_LOGIN)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Cookie"))
                .andReturn();
    }

    private void assertCookieSessionValid(
            MvcResult loginResult, Cookie accessCookie, Cookie refreshCookie) throws Exception {
        String json = loginResult.getResponse().getContentAsString();
        JsonNode node = jsonMapper.readTree(json);
        List<String> setCookies = loginResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(node.has("accessToken")).isFalse();
        assertThat(node.has("refreshToken")).isFalse();
        assertThat(json).doesNotContain("\"accessToken\"").doesNotContain("\"refreshToken\"");
        assertThat(loginResult.getResponse().getHeader(HttpHeaders.CACHE_CONTROL))
                .isEqualTo("no-store");
        assertThat(loginResult.getResponse().getHeader(HttpHeaders.PRAGMA)).isEqualTo("no-cache");
        assertThat(accessCookie).isNotNull();
        assertThat(refreshCookie).isNotNull();
        assertThat(setCookies)
                .anyMatch(c ->
                        c.startsWith("codearena_access=")
                                && c.contains("HttpOnly")
                                && c.contains("SameSite=Strict"))
                .anyMatch(c ->
                        c.startsWith("codearena_refresh=")
                                && c.contains("HttpOnly")
                                && c.contains("SameSite=Strict"));
    }

    private void verifyCookieProfileRefreshAndLogout(
            String username, Cookie accessCookie, Cookie refreshCookie) throws Exception {
        mockMvc.perform(get(ApiRoutes.USERS_ME).cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
        MvcResult refreshed = performCookieRefresh(refreshCookie);
        Cookie rotatedRefresh = refreshed.getResponse().getCookie("codearena_refresh");
        assertThat(rotatedRefresh).isNotNull();
        assertThat(rotatedRefresh.getValue()).isNotEqualTo(refreshCookie.getValue());
        JsonNode refreshedNode = jsonMapper.readTree(refreshed.getResponse().getContentAsString());
        assertThat(refreshedNode.has("accessToken")).isFalse();
        assertThat(refreshedNode.has("refreshToken")).isFalse();
        assertLogoutClearsCookies(accessCookie, rotatedRefresh);
    }

    private MvcResult performCookieRefresh(Cookie refreshCookie) throws Exception {
        return mockMvc.perform(post(ApiRoutes.AUTH_REFRESH).cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Cookie"))
                .andReturn();
    }

    private void assertLogoutClearsCookies(Cookie accessCookie, Cookie rotatedRefresh)
            throws Exception {
        MvcResult logoutResult =
                mockMvc.perform(post(ApiRoutes.AUTH_LOGOUT).cookie(accessCookie, rotatedRefresh))
                        .andExpect(status().isNoContent())
                        .andReturn();
        List<String> cleared = logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cleared)
                .anyMatch(c -> c.startsWith("codearena_access=") && c.contains("Max-Age=0"))
                .anyMatch(c -> c.startsWith("codearena_refresh=") && c.contains("Max-Age=0"));
        mockMvc.perform(post(ApiRoutes.AUTH_REFRESH).cookie(rotatedRefresh))
                .andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions performLogin(
            String identifier, String password) throws Exception {
        String json = "{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}";
        return mockMvc.perform(
                post(ApiRoutes.AUTH_LOGIN)
                        .header(
                                AuthCookieService.CLIENT_TYPE_HEADER,
                                AuthCookieService.CLI_CLIENT_TYPE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json));
    }

    private org.springframework.test.web.servlet.ResultActions performRefresh(String refreshToken)
            throws Exception {
        return mockMvc.perform(
                post(ApiRoutes.AUTH_REFRESH)
                        .header(
                                AuthCookieService.CLIENT_TYPE_HEADER,
                                AuthCookieService.CLI_CLIENT_TYPE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private JsonNode loginJson(String identifier, String password) throws Exception {
        MvcResult result =
                performLogin(identifier, password).andExpect(status().isOk()).andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode refreshJson(String refreshToken) throws Exception {
        MvcResult result = performRefresh(refreshToken).andExpect(status().isOk()).andReturn();
        return jsonMapper.readTree(result.getResponse().getContentAsString());
    }

    private User seedUser(String username, UserRole role) {
        Instant now = clockPort.now();
        return userRepository.save(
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

    private String seedAndLogin(String username, UserRole role) throws Exception {
        seedUser(username, role);
        return loginJson(username, "StrongPass1").get("accessToken").asString();
    }

    private String expiredJwt(User user) {
        Instant issuedAt = clockPort.now().minusSeconds(3600);
        Instant expiresAt = clockPort.now().minusSeconds(60);
        return Jwts.builder()
                .issuer(jwtIssuer)
                .subject(Long.toString(user.id()))
                .claim("username", user.username())
                .claim("role", user.role().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
