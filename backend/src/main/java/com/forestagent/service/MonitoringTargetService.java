package com.forestagent.service;

import com.forestagent.dto.MonitoringPreflightDto;
import com.forestagent.repository.MonitoringTargetQuery;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class MonitoringTargetService {
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;
    private final MonitoringTargetQuery query;
    public MonitoringTargetService(MonitoringTargetQuery query) { this.query = query; }

    public static void validate(int limit, MonitoringPreflightDto.Cursor cursor) {
        if (limit < 1 || limit > MAX_LIMIT) throw new IllegalArgumentException("Invalid diagnostic limit");
        if (cursor != null && (cursor.startAt() == null || cursor.id() == null || !cursor.id().matches("[1-9][0-9]{0,18}")))
            throw new IllegalArgumentException("Invalid diagnostic cursor");
        if (cursor != null && Long.parseLong(cursor.id()) < 1) throw new IllegalArgumentException("Invalid diagnostic cursor");
    }
    @Transactional(readOnly = true, timeout = 10, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public MonitoringPreflightDto inspect(int limit, MonitoringPreflightDto.Cursor cursor) {
        validate(limit, cursor);
        var at = query.selectionTime();
        var counts = query.counts(at);
        var rows = query.select(at, limit, cursor);
        boolean more = rows.size() > limit;
        var targets = java.util.List.copyOf(rows.subList(0, Math.min(rows.size(), limit)));
        var last = more ? targets.getLast() : null;
        var next = last == null ? null : new MonitoringPreflightDto.Cursor(last.startAt(), last.id());
        return new MonitoringPreflightDto("PREPARED_ONLY", false, false, false, false, at, limit,
                counts.get("eligible"), targets.size(), more, next, counts, targets, "NOT_CHECKED");
    }
    @Transactional(readOnly = true, timeout = 10, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public java.util.List<com.forestagent.dto.MonitoringTargetDto> approved(int limit, MonitoringPreflightDto.Cursor cursor, java.util.Set<Long> ids) {
        validate(limit, cursor);
        return query.select(query.selectionTime(), limit, cursor, ids);
    }
}
