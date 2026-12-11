package com.forestagent.dto;

import java.time.Instant;

public record NotificationDto(String id, String recommendationId, String planId, String title,
        String message, Instant createdAt, Instant readAt, boolean isSample) {}
