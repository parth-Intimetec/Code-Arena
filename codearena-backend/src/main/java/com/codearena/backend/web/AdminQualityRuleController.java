package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.quality.QualityRuleResponse;
import com.codearena.contracts.quality.UpdateQualityRuleRequest;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.quality.QualityRuleConfig;
import com.codearena.domain.quality.QualityRuleManagementService;
import com.codearena.domain.quality.UpdateQualityRuleCommand;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
public class AdminQualityRuleController {

    private final QualityRuleManagementService ruleManagementService;

    public AdminQualityRuleController(QualityRuleManagementService ruleManagementService) {
        this.ruleManagementService = ruleManagementService;
    }

    @GetMapping(ApiRoutes.ADMIN_QUALITY_RULES)
    public List<QualityRuleResponse> listRules(@AuthenticationPrincipal AuthenticatedActor actor) {
        return ruleManagementService.listRules(actor).stream()
                .map(QualityDtoMapper::toRuleResponse)
                .toList();
    }

    @PatchMapping(ApiRoutes.ADMIN_QUALITY_RULES + "/{ruleCode}")
    public QualityRuleResponse updateRule(
            @PathVariable String ruleCode,
            @Valid @RequestBody UpdateQualityRuleRequest request,
            @AuthenticationPrincipal AuthenticatedActor actor,
            HttpServletRequest httpRequest) {
        UpdateQualityRuleCommand command =
                new UpdateQualityRuleCommand(
                        request.defaultSeverity(),
                        request.penaltyPoints(),
                        request.enabled(),
                        request.configJson());
        QualityRuleConfig updated =
                ruleManagementService.updateRule(
                        ruleCode, command, actor, new RequestContext(httpRequest.getRemoteAddr()));
        return QualityDtoMapper.toRuleResponse(updated);
    }
}
