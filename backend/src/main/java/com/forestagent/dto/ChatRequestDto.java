package com.forestagent.dto;

public record ChatRequestDto(String sessionId, String message, boolean isSample) {}
