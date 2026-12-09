package com.forestagent.dto;

public record UnavailableDto(String status, String reason, boolean isSample) {
    public static UnavailableDto of(String reason, boolean isSample) {
        return new UnavailableDto("UNAVAILABLE", reason, isSample);
    }
}
