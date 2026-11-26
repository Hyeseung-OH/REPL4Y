package com.repl4y.domain.fortune.prompt;

import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.global.util.HashUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Year;

@Slf4j
@Component
// 클로드에 전송할 프롬프트를 조립하는 클래스
public class PromptBuilder {

    //클로드에게 역할과 응답 형식을 지정하는 시스템 프롬프트
    @Value("${fortune.prompt.system}")
    private String systemPrompt;

    @Value("${fortune.cache.salt}")
    private String cacheSalt;

    // 유저 프롬프트 조립
    public String buildUserPrompt(FortuneRequest request) {
        FortuneRequest.UserInfo user = request.getUser();
        FortuneRequest.AstroData astro = request.getAstroData();
        int currentYear = Year.now().getValue();

        log.info("astroData fingerprint: {}", HashUtil.sha256(astro.getSaju() + astro.getZiwei() + astro.getNatal()));

        return """
                현재 연도: %d년
                성별: %s
                생년월일: %s %d시 %d분
                
                === 사주팔자 ===
                %s
                
                === 자미두수 명반 ===
                %s
                
                === 출생차트 ===
                %s
                """.formatted(
                currentYear,
                "M".equals(user.getGender()) ? "남성" : "여성",
                user.getBirthDate(),
                user.getBirthHour(),
                user.getBirthMinute(),
                astro.getSaju(),
                astro.getZiwei(),
                astro.getNatal()
        );
    }

    // 시스템 프롬프트 반환
    public String getSystemPrompt() {
        return systemPrompt.replace("\\n", "\n");
    }

    // SHA256 해시 키 생성
    public String buildCacheKey(FortuneRequest request) {
        FortuneRequest.UserInfo user = request.getUser();
        String raw = user.getBirthDate()
                + "|" + user.getBirthHour()
                + "|" + user.getBirthMinute()
                + "|" + user.getGender()
                + "|" + user.getBirthPlace().getLatitude()
                + "|" + user.getBirthPlace().getLongitude()
                + "|" + cacheSalt;;

        return "fortune:" + HashUtil.sha256(raw);
    }
}
