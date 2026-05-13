package com.repl4y.domain.ratelimit.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.ratelimit.service.RateLimitService;
import com.repl4y.global.exception.ErrorCode;
import com.repl4y.global.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;


@Slf4j
@Component
@RequiredArgsConstructor
// 요청 IP 추출
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimitService rateLimitService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {

        String clientIp = getClientIp(request);

        if (!rateLimitService.isAllowed(clientIp)) {
            log.warn("Rate limit 초과. ip={}", clientIp);
            response.setStatus(429); // 429: TOO_MANY_REQUESTS
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    objectMapper.writeValueAsString(ApiResponse.error(ErrorCode.TOO_MANY_REQUEST))
            );
            return false;
        }

        return true;
    }

    private String getClientIp(HttpServletRequest request) {
        // Nginx 리버스 프록시 환경에서 실제 클라이언트 IP 추출
        String ip = request.getHeader("X-Forwarded-For");

        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }

        return request.getRemoteAddr();
    }
}
