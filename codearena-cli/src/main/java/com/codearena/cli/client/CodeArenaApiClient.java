package com.codearena.cli.client;

import com.codearena.cli.session.CliSession;
import com.codearena.cli.session.SessionStore;
import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.identity.AuthTokenResponse;
import com.codearena.contracts.identity.LoginRequest;
import com.codearena.contracts.identity.RefreshTokenRequest;
import com.codearena.contracts.identity.RegisterRequest;
import com.codearena.contracts.identity.RegisterResponse;
import com.codearena.contracts.identity.UserProfileResponse;
import com.codearena.contracts.learning.AiStatusResponse;
import com.codearena.contracts.learning.CoachGuidanceResponse;
import com.codearena.contracts.learning.CoachRequest;
import com.codearena.contracts.learning.LeaderboardEntryResponse;
import com.codearena.contracts.learning.NextHintRequest;
import com.codearena.contracts.learning.SubmissionAiReviewResponse;
import com.codearena.contracts.learning.UpdateAiStatusRequest;
import com.codearena.contracts.learning.UserProgressResponse;
import com.codearena.contracts.learning.UserRecommendationsResponse;
import com.codearena.contracts.problem.ProblemDetailResponse;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import com.codearena.contracts.problem.StarterFileResponse;
import com.codearena.contracts.problem.TopicResponse;
import com.codearena.contracts.quality.QualityRuleResponse;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.contracts.quality.UpdateQualityRuleRequest;
import com.codearena.contracts.submission.CreateSubmissionRequest;
import com.codearena.contracts.submission.SubmissionAcceptedResponse;
import com.codearena.contracts.submission.SubmissionResultResponse;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import java.util.List;

public class CodeArenaApiClient {

    private final HttpTransport transport;
    private final SessionStore sessionStore;

    public CodeArenaApiClient(SessionStore sessionStore) {
        this(sessionStore, new HttpTransport(sessionStore));
    }

    public CodeArenaApiClient(SessionStore sessionStore, HttpTransport transport) {
        this.sessionStore = sessionStore;
        this.transport = transport;
    }

    public RegisterResponse register(RegisterRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.postPublic(
                                ApiRoutes.AUTH_REGISTER,
                                transport.toJson(request),
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, RegisterResponse.class);
    }

    public AuthTokenResponse login(LoginRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.postPublic(
                                ApiRoutes.AUTH_LOGIN,
                                transport.toJson(request),
                                HttpTransport.STANDARD_TIMEOUT));
        AuthTokenResponse tokens = transport.readValue(body, AuthTokenResponse.class);
        CliSession current = sessionStore.load();
        sessionStore.save(
                current.withTokens(
                        tokens.accessToken(),
                        tokens.refreshToken(),
                        tokens.user().username(),
                        tokens.user().role().name()));
        return tokens;
    }

    public void logout() {
        CliSession current = sessionStore.load();
        try {
            if (current.hasRefreshToken()) {
                String json = transport.toJson(new RefreshTokenRequest(current.refreshToken()));
                transport.send(
                        ApiRequestSpec.post(
                                ApiRoutes.AUTH_LOGOUT, json, HttpTransport.STANDARD_TIMEOUT));
            }
        } catch (CliApiException ignored) {
            // Always clear local session even if server logout fails.
        } finally {
            sessionStore.clearTokens();
        }
    }

    public UserProfileResponse whoami() {
        String body =
                transport.send(
                        ApiRequestSpec.get(ApiRoutes.USERS_ME, HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, UserProfileResponse.class);
    }

    public List<TopicResponse> listTopics() {
        String body =
                transport.send(
                        ApiRequestSpec.get(ApiRoutes.TOPICS, HttpTransport.STANDARD_TIMEOUT));
        return transport.readList(body, TopicResponse.class);
    }

    public PageResponse<ProblemSummaryResponse> listProblems(ProblemQuery query) {
        String path = ApiRoutes.PROBLEMS + query.toQueryString();
        String body = transport.send(ApiRequestSpec.get(path, HttpTransport.STANDARD_TIMEOUT));
        return transport.readPage(body, ProblemSummaryResponse.class);
    }

    public ProblemDetailResponse getProblem(long problemId) {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.PROBLEMS + "/" + problemId,
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, ProblemDetailResponse.class);
    }

    public StarterFileResponse getStarter(long problemId) {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.PROBLEMS + "/" + problemId + "/starter",
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, StarterFileResponse.class);
    }

    public SubmissionAcceptedResponse submitCode(CreateSubmissionRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.post(
                                ApiRoutes.SUBMISSIONS,
                                transport.toJson(request),
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, SubmissionAcceptedResponse.class);
    }

    public PageResponse<SubmissionSummaryResponse> listSubmissions(int page, int size) {
        String path =
                ApiRoutes.SUBMISSIONS + "?page=" + Math.max(0, page) + "&size=" + Math.max(1, size);
        String body = transport.send(ApiRequestSpec.get(path, HttpTransport.STANDARD_TIMEOUT));
        return transport.readPage(body, SubmissionSummaryResponse.class);
    }

    public SubmissionSummaryResponse getSubmission(long submissionId) {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.SUBMISSIONS + "/" + submissionId,
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, SubmissionSummaryResponse.class);
    }

    public SubmissionResultResponse getSubmissionResult(long submissionId) {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.SUBMISSIONS + "/" + submissionId + "/result",
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, SubmissionResultResponse.class);
    }

    public SubmissionQualityReportResponse getSubmissionQuality(long submissionId) {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.SUBMISSIONS + "/" + submissionId + "/quality",
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, SubmissionQualityReportResponse.class);
    }

    public CoachGuidanceResponse coachProblem(long problemId, CoachRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.post(
                                ApiRoutes.PROBLEMS + "/" + problemId + "/coach",
                                transport.toJson(request),
                                HttpTransport.AI_TIMEOUT));
        return transport.readValue(body, CoachGuidanceResponse.class);
    }

    public CoachGuidanceResponse requestNextHint(long problemId, NextHintRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.post(
                                ApiRoutes.PROBLEMS + "/" + problemId + "/hints",
                                transport.toJson(request),
                                HttpTransport.AI_TIMEOUT));
        return transport.readValue(body, CoachGuidanceResponse.class);
    }

    public SubmissionAiReviewResponse reviewSubmission(long submissionId) {
        String body =
                transport.send(
                        ApiRequestSpec.post(
                                ApiRoutes.SUBMISSIONS + "/" + submissionId + "/ai-review",
                                "",
                                HttpTransport.AI_TIMEOUT));
        return transport.readValue(body, SubmissionAiReviewResponse.class);
    }

    public UserProgressResponse getProgress() {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.USERS_ME_PROGRESS, HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, UserProgressResponse.class);
    }

    public UserRecommendationsResponse getRecommendations() {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.USERS_ME_RECOMMENDATIONS, HttpTransport.AI_TIMEOUT));
        return transport.readValue(body, UserRecommendationsResponse.class);
    }

    public PageResponse<LeaderboardEntryResponse> getLeaderboard(int page, int size) {
        String path =
                ApiRoutes.LEADERBOARD + "?page=" + Math.max(0, page) + "&size=" + Math.max(1, size);
        String body = transport.send(ApiRequestSpec.get(path, HttpTransport.STANDARD_TIMEOUT));
        return transport.readPage(body, LeaderboardEntryResponse.class);
    }

    public ProblemSummaryResponse deactivateProblem(long problemId) {
        String body =
                transport.send(
                        ApiRequestSpec.patch(
                                ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/deactivate",
                                "",
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, ProblemSummaryResponse.class);
    }

    public ProblemSummaryResponse activateProblem(long problemId) {
        String body =
                transport.send(
                        ApiRequestSpec.patch(
                                ApiRoutes.AUTHOR_PROBLEMS + "/" + problemId + "/activate",
                                "",
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, ProblemSummaryResponse.class);
    }

    public List<QualityRuleResponse> listQualityRules() {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.ADMIN_QUALITY_RULES, HttpTransport.STANDARD_TIMEOUT));
        return transport.readList(body, QualityRuleResponse.class);
    }

    public QualityRuleResponse updateQualityRule(
            String ruleCode, UpdateQualityRuleRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.patch(
                                ApiRoutes.ADMIN_QUALITY_RULES + "/" + ruleCode,
                                transport.toJson(request),
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, QualityRuleResponse.class);
    }

    public AiStatusResponse getAiStatus() {
        String body =
                transport.send(
                        ApiRequestSpec.get(
                                ApiRoutes.ADMIN_AI_STATUS, HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, AiStatusResponse.class);
    }

    public AiStatusResponse updateAiStatus(UpdateAiStatusRequest request) {
        String body =
                transport.send(
                        ApiRequestSpec.patch(
                                ApiRoutes.ADMIN_AI_STATUS,
                                transport.toJson(request),
                                HttpTransport.STANDARD_TIMEOUT));
        return transport.readValue(body, AiStatusResponse.class);
    }
}
