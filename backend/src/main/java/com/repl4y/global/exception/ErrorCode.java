package com.repl4y.global.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    // ========== 공통 에러 ==========
    VALIDATION_FAILED("CMN001", HttpStatus.BAD_REQUEST, "입력값 검증에 실패했습니다."),
    INTERNAL_ERROR("CMN002", HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),
    INVALID_INPUT_VALUE("CMN003", HttpStatus.BAD_REQUEST, "잘못된 입력값입니다."),
    INVALID_TYPE_VALUE("CMN004", HttpStatus.BAD_REQUEST, "잘못된 타입의 값입니다."),
    MISSING_REQUEST_PARAMETER("CMN005", HttpStatus.BAD_REQUEST, "필수 요청 파라미터가 누락되었습니다."),
    UNAUTHORIZED("CMN006", HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    TOO_MANY_REQUEST("CMN007", HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 시도해 주세요."),

    // ========== 서버 과부하 ==========
    SERVER_BUSY("SRV001", HttpStatus.TOO_MANY_REQUESTS, "현재 요청이 많아 처리할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    ANALYSIS_UNAVAILABLE("SRV002", HttpStatus.SERVICE_UNAVAILABLE, "지금은 새 분석을 시작할 수 없습니다. 잠시 후 다시 시도해 주세요."),

    // ========== Claude API 에러 ==========
    CLAUDE_API_ERROR("CLD001", HttpStatus.INTERNAL_SERVER_ERROR, "AI 분석 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),
    CLAUDE_PARSE_ERROR("CLD002", HttpStatus.INTERNAL_SERVER_ERROR, "AI 응답을 처리하는 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),
    CLAUDE_TOKEN_LIMIT("CLD003", HttpStatus.INTERNAL_SERVER_ERROR, "AI 응답이 너무 길어 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.");

    private final String code;
    private final HttpStatus status;
    private final String message;

    ErrorCode(String code, HttpStatus status, String message) {
        this.code = code;
        this.status = status;
        this.message = message;
    }
}