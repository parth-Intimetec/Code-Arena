package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.contracts.submission.CreateSubmissionRequest;
import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionAcceptedResponse;
import com.codearena.contracts.submission.SubmissionResultResponse;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.quality.SubmissionQualityService;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.SubmissionService;
import com.codearena.domain.submission.SubmissionSummaryView;
import com.codearena.domain.submission.SubmissionValidationPolicy;
import com.codearena.domain.submission.SubmitCodeCommand;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@PreAuthorize("hasAnyRole('LEARNER', 'PROBLEM_AUTHOR', 'ADMIN')")
public class SubmissionController {

    private final SubmissionService submissionService;
    private final SubmissionQualityService qualityService;

    public SubmissionController(
            SubmissionService submissionService, SubmissionQualityService qualityService) {
        this.submissionService = submissionService;
        this.qualityService = qualityService;
    }

    @PostMapping(ApiRoutes.SUBMISSIONS)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionAcceptedResponse submitJson(
            @Valid @RequestBody CreateSubmissionRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        SubmitCodeCommand command =
                new SubmitCodeCommand(
                        request.problemId(),
                        request.language(),
                        request.fileName(),
                        request.sourceCode());
        Submission saved =
                submissionService.submit(
                        command, actor, new RequestContext(httpRequest.getRemoteAddr()));
        return SubmissionDtoMapper.toAcceptedResponse(saved);
    }

    @PostMapping(
            value = ApiRoutes.SUBMISSIONS_UPLOAD,
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionAcceptedResponse submitFile(
            @RequestParam("problemId") long problemId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        String fileName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String sourceCode = readUploadBytes(file);
        SubmitCodeCommand command =
                new SubmitCodeCommand(problemId, ProgrammingLanguage.JAVA, fileName, sourceCode);
        Submission saved =
                submissionService.submit(
                        command, actor, new RequestContext(httpRequest.getRemoteAddr()));
        return SubmissionDtoMapper.toAcceptedResponse(saved);
    }

    @GetMapping(ApiRoutes.SUBMISSIONS)
    public PageResponse<SubmissionSummaryResponse> listOwnSubmissions(
            @AuthenticationPrincipal AuthenticatedActor actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageSlice<SubmissionSummaryView> slice =
                submissionService.listOwnSubmissions(actor, new PageRequest(page, size));
        return IdentityDtoMapper.toPageResponse(slice, SubmissionDtoMapper::toSummaryResponse);
    }

    @GetMapping(ApiRoutes.SUBMISSIONS + "/{submissionId}")
    public SubmissionSummaryResponse getSubmission(
            @PathVariable long submissionId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return SubmissionDtoMapper.toSummaryResponse(
                submissionService.getSubmission(submissionId, actor));
    }

    @GetMapping(ApiRoutes.SUBMISSIONS + "/{submissionId}/result")
    public SubmissionResultResponse getSubmissionResult(
            @PathVariable long submissionId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return SubmissionDtoMapper.toResultResponse(
                submissionService.getSubmissionResult(submissionId, actor));
    }

    @GetMapping(ApiRoutes.SUBMISSIONS + "/{submissionId}/quality")
    public SubmissionQualityReportResponse getSubmissionQuality(
            @PathVariable long submissionId, @AuthenticationPrincipal AuthenticatedActor actor) {
        return QualityDtoMapper.toReportResponse(
                qualityService.getSubmissionQuality(submissionId, actor));
    }

    private String readUploadBytes(MultipartFile file) {
        if (file.getSize() > SubmissionValidationPolicy.MAX_SOURCE_BYTES) {
            throw new DomainValidationException(
                    "SOURCE_TOO_LARGE",
                    "Uploaded file exceeds "
                            + SubmissionValidationPolicy.MAX_SOURCE_BYTES
                            + " bytes");
        }
        try {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new DomainValidationException("INVALID_UPLOAD", "Could not read uploaded file");
        }
    }
}
