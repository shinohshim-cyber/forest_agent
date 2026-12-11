package com.forestagent.service;

import com.forestagent.dto.*;
import com.forestagent.repository.*;
import com.forestagent.utils.RequestValues;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
@Transactional(readOnly = true)
public class NotificationService {
    private final NotificationRepository notifications;
    private final PlanRecommendationRepository proposals;
    private final PlanStore plans;
    private final DemoProposalEvidence metadata;
    public NotificationService(NotificationRepository notifications, PlanRecommendationRepository proposals, PlanStore plans, DemoProposalEvidence metadata) {
        this.notifications = notifications; this.proposals = proposals; this.plans = plans; this.metadata = metadata;
    }
    public PageDto<NotificationDto> list(boolean sample, boolean unread, int page, int size) {
        RequestValues.page(page, size);
        var rows = notifications.search(sample, unread, PageRequest.of(page, size, Sort.by("createdAt").descending().and(Sort.by("id").descending())));
        return new PageDto<>(rows.getContent().stream().map(row -> {
            if (row.getRecommendation().getForest().getIsSample() != sample) throw PlanPolicy.failure("PLAN_REFERENCE_CONFLICT", "알림의 장소 모드가 일치하지 않습니다.");
            return metadata.decorate(new NotificationDto(row.getId().toString(), row.getRecommendation().getId().toString(), row.getRecommendation().getPlan().getId().toString(),
                    row.getTitle(), row.getMessage(), row.getCreatedAt(), row.getReadAt(), sample));
        }).toList(), page, size, rows.getTotalElements());
    }
    @Transactional(timeout = 5)
    public NotificationDto read(String id, boolean sample) {
        var row = notifications.lock(RequestValues.id(id)).orElseThrow(() -> new com.forestagent.exception.ApiFailure(
                org.springframework.http.HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", "알림이 없습니다."));
        var proposal = row.getRecommendation();
        if (proposal.getPlan().getForest().getIsSample() != sample || proposal.getForest().getIsSample() != sample)
            throw new com.forestagent.exception.ApiFailure(org.springframework.http.HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", "해당 모드의 알림이 없습니다.");
        row.markRead(); notifications.flush();
        return metadata.decorate(new NotificationDto(row.getId().toString(), proposal.getId().toString(), proposal.getPlan().getId().toString(),
                row.getTitle(), row.getMessage(), row.getCreatedAt(), row.getReadAt(), sample));
    }
    public List<ProposalDto> proposals(String id, boolean sample) {
        plans.detail(id, sample);
        return proposals.findByPlanIdOrderByCreatedAtDescIdDesc(RequestValues.id(id)).stream().map(row -> {
            if (row.getForest().getIsSample() != sample) throw PlanPolicy.failure("PLAN_REFERENCE_CONFLICT", "제안의 장소 모드가 일치하지 않습니다.");
            return metadata.decorate(new ProposalDto(row.getId().toString(), row.getPlan().getId().toString(), row.getBasePlanVersion().toString(), row.getForest().getId().toString(),
                    row.getStartAt(), row.getEndAt(), row.getOldScore() == null ? null : row.getOldScore().getId().toString(),
                    row.getNewScore() == null ? null : row.getNewScore().getId().toString(), row.getEnvironmentVersion(), row.getReason(), row.getStatus().name(),
                    row.getCreatedAt(), row.getExpiresAt(), row.getDecidedAt(), sample));
        }).toList();
    }
}
