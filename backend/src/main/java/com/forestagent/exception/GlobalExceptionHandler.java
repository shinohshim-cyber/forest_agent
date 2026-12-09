package com.forestagent.exception;

import com.forestagent.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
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
