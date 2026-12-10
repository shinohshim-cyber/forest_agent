package com.forestagent.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.forestagent.dto.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component("internalRequestContextFilter")
@Order(1)
public class RequestContextFilter extends OncePerRequestFilter {
    private final byte[] token;
    private final ObjectMapper mapper;

    public RequestContextFilter(@Value("${forest.internal-api-token}") String token, ObjectMapper mapper) {
        if (token.isBlank()) {
            throw new IllegalArgumentException("INTERNAL_API_TOKEN must be configured");
        }
        this.token = token.getBytes(StandardCharsets.UTF_8);
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String path = request.getServletPath();
        String requestId = UUID.randomUUID().toString();
        if (path.startsWith("/internal/") && request.getHeader("X-Request-Id") != null) {
            try { requestId = UUID.fromString(request.getHeader("X-Request-Id")).toString(); }
            catch (IllegalArgumentException ignored) { /* Generate a fresh ID for malformed input. */ }
        }
        request.setAttribute("requestId", requestId);
        response.setHeader("X-Request-Id", requestId);
        if (path.equals("/internal") || path.startsWith("/internal/")) {
            String supplied = request.getHeader("X-Internal-Token");
            if (supplied == null || !MessageDigest.isEqual(token, supplied.getBytes(StandardCharsets.UTF_8))) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                mapper.writeValue(response.getWriter(),
                        new ApiError("UNAUTHORIZED", "내부 API 인증이 필요합니다.", requestId, null));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
