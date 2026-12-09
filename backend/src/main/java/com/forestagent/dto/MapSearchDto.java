package com.forestagent.dto;

import java.time.Instant;
import java.util.List;

public record MapSearchDto(List<MapPlaceDto> items, long total, boolean hasMore,
        String source, Instant fetchedAt) {
}
