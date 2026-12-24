package com.codearena.backend.web;

import com.codearena.contracts.problem.CreateProblemRequest;
import com.codearena.contracts.problem.CreateTestCaseRequest;
import com.codearena.contracts.problem.HintAuthorResponse;
import com.codearena.contracts.problem.ProblemDetailResponse;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import com.codearena.contracts.problem.StarterFileResponse;
import com.codearena.contracts.problem.TestCaseAuthorResponse;
import com.codearena.contracts.problem.TestCasePublicResponse;
import com.codearena.contracts.problem.TopicResponse;
import com.codearena.contracts.problem.UpdateProblemRequest;
import com.codearena.contracts.problem.UpsertHintRequest;
import com.codearena.domain.problem.CreateProblemCommand;
import com.codearena.domain.problem.CreateTestCaseCommand;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemDetail;
import com.codearena.domain.problem.ProblemHint;
import com.codearena.domain.problem.StarterFile;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.problem.Topic;
import com.codearena.domain.problem.UpdateProblemCommand;
import com.codearena.domain.problem.UpsertHintCommand;
import java.util.List;
import java.util.Optional;

final class ProblemDtoMapper {

    private ProblemDtoMapper() {}

    static TopicResponse toTopicResponse(Topic topic) {
        return new TopicResponse(topic.id(), topic.code(), topic.name(), topic.description());
    }

    static ProblemSummaryResponse toProblemSummary(Problem problem) {
        List<TopicResponse> topics =
                problem.topics().stream().map(ProblemDtoMapper::toTopicResponse).toList();
        return new ProblemSummaryResponse(
                problem.id(),
                problem.slug(),
                problem.title(),
                problem.difficulty(),
                problem.difficultyRating(),
                topics,
                problem.active());
    }

    static ProblemDetailResponse toProblemDetail(ProblemDetail detail) {
        Problem problem = detail.problem();
        List<TopicResponse> topics =
                problem.topics().stream().map(ProblemDtoMapper::toTopicResponse).toList();
        List<TestCasePublicResponse> samples =
                detail.sampleTestCases().stream().map(ProblemDtoMapper::toTestCasePublic).toList();
        return new ProblemDetailResponse(
                problem.id(),
                problem.slug(),
                problem.title(),
                problem.difficulty(),
                problem.difficultyRating(),
                problem.descriptionMd(),
                problem.constraints(),
                topics,
                samples,
                problem.timeLimitMs(),
                problem.memoryLimitKb(),
                problem.comparisonPolicy(),
                problem.starterCode());
    }

    static StarterFileResponse toStarterFileResponse(StarterFile starter) {
        return new StarterFileResponse(
                starter.problemId(), starter.slug(), starter.fileName(), starter.starterCode());
    }

    static TestCasePublicResponse toTestCasePublic(TestCase testCase) {
        return new TestCasePublicResponse(
                testCase.id(),
                testCase.visibility(),
                testCase.input(),
                testCase.expectedOutput(),
                testCase.sortOrder());
    }

    static TestCaseAuthorResponse toTestCaseAuthor(TestCase testCase) {
        return new TestCaseAuthorResponse(
                testCase.id(),
                testCase.visibility(),
                testCase.input(),
                testCase.expectedOutput(),
                testCase.sortOrder(),
                testCase.active());
    }

    static HintAuthorResponse toHintAuthor(ProblemHint hint) {
        return new HintAuthorResponse(hint.id(), hint.hintLevel(), hint.contentMd());
    }

    static CreateProblemCommand toCreateProblemCommand(CreateProblemRequest request) {
        return new CreateProblemCommand(
                request.slug(),
                request.title(),
                request.difficulty(),
                Optional.ofNullable(request.difficultyRating()),
                request.descriptionMd(),
                request.constraints(),
                request.starterCode(),
                request.timeLimitMs(),
                request.memoryLimitKb(),
                request.comparisonPolicy(),
                request.topicCodes(),
                Optional.ofNullable(request.driverCode()).filter(s -> !s.isBlank()));
    }

    static UpdateProblemCommand toUpdateProblemCommand(UpdateProblemRequest request) {
        return new UpdateProblemCommand(
                request.title(),
                request.difficulty(),
                Optional.ofNullable(request.difficultyRating()),
                request.descriptionMd(),
                request.constraints(),
                request.starterCode(),
                request.timeLimitMs(),
                request.memoryLimitKb(),
                request.comparisonPolicy(),
                request.topicCodes(),
                Optional.ofNullable(request.driverCode()).filter(s -> !s.isBlank()));
    }

    static CreateTestCaseCommand toCreateTestCaseCommand(
            long problemId, CreateTestCaseRequest request) {
        return new CreateTestCaseCommand(
                problemId,
                request.visibility(),
                request.input(),
                request.expectedOutput(),
                request.sortOrder());
    }

    static List<UpsertHintCommand> toUpsertHintCommands(List<UpsertHintRequest> requests) {
        return requests.stream()
                .map(req -> new UpsertHintCommand(req.hintLevel(), req.contentMd()))
                .toList();
    }
}
