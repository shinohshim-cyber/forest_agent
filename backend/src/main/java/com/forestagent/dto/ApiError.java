package com.forestagent.dto;

public record ApiError(String code, String message, String requestId, Object details) {
}
