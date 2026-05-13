package com.repl4y.global.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

// SHA-256 해시 유틸리티 클래스, Redis 캐시 키 생성에 사용
public class HashUtil {

    private HashUtil() {}

    // 입력 문자열을 SHA-256으로 해시하여 64자리 hex 문자열로 반환
    public static String sha256(String input) {
        try {
            // MessageDigest: Java 표준 라이브러리 해시 계산기
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // 문자열을 UTF-8 바이트 배열로 변환 후 해시 계산
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));

            // 바이트 배열 → 16진수 문자열 변환
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                // "%02x": 2자리 소문자 hex, 1자리면 앞에 0 패딩 (예: 0x0a → "0a")
                hexString.append(String.format("%02x", b));
            }

            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
        }
    }
}
