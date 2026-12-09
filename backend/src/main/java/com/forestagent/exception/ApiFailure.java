package com.forestagent.exception;

import org.springframework.http.HttpStatus;

public class ApiFailure extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public ApiFailure(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }

    public static ApiFailure badRequest() {
        return new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청 조건을 확인해주세요.");
    }

    public static ApiFailure notFound() {
        return new ApiFailure(HttpStatus.NOT_FOUND, "FOREST_NOT_FOUND", "해당 데이터 모드의 산림을 찾을 수 없습니다.");
    }

    public static ApiFailure notConfigured(String feature) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "FEATURE_NOT_CONFIGURED",
                feature + " 설정이 준비되지 않았습니다.");
    }
}
