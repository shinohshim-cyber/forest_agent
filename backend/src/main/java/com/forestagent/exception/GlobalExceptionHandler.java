package com.forestagent.exception;

import com.forestagent.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.HttpRequestMethodNotSupportedException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler({org.springframework.dao.OptimisticLockingFailureException.class,
            org.springframework.dao.PessimisticLockingFailureException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handlePlanConflict(Exception error, HttpServletRequest request) {
        return new ApiError("PLAN_WRITE_CONFLICT", "일정 저장이 충돌했습니다. 최신 상태를 조회한 뒤 다시 확인해주세요.",
                (String) request.getAttribute("requestId"), null);
    }

    @ExceptionHandler(ApiFailure.class)
    public ResponseEntity<ApiError> handleApi(ApiFailure error, HttpServletRequest request) {
        return ResponseEntity.status(error.getStatus()).body(new ApiError(error.getCode(), error.getMessage(),
                (String) request.getAttribute("requestId"), null));
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInput(Exception error, HttpServletRequest request) {
        return new ApiError("INVALID_REQUEST", "요청 형식과 필수 조건을 확인해주세요.",
                (String) request.getAttribute("requestId"), null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public ApiError handleMethod(Exception error, HttpServletRequest request) {
        return new ApiError("METHOD_NOT_ALLOWED", "지원하지 않는 요청 방식입니다.",
                (String) request.getAttribute("requestId"), null);
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiError handleDatabase(Exception error, HttpServletRequest request) {
        return new ApiError("DATABASE_UNAVAILABLE", "데이터베이스 요청을 완료하지 못했습니다.",
                (String) request.getAttribute("requestId"), null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(NoResourceFoundException error, HttpServletRequest request) {
        return new ApiError("NOT_FOUND", "요청한 API를 찾을 수 없습니다.",
                (String) request.getAttribute("requestId"), null);
    }

    @ExceptionHandler(UpstreamException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ApiError handleUpstream(UpstreamException error, HttpServletRequest request) {
        return new ApiError("AI_SERVER_UNAVAILABLE", error.getMessage(),
                (String) request.getAttribute("requestId"), null);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handleUnexpected(Exception error, HttpServletRequest request) {
        return new ApiError("INTERNAL_ERROR", "요청을 처리할 수 없습니다.",
                (String) request.getAttribute("requestId"), null);
    }
}
