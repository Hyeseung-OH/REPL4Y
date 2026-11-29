package com.repl4y.domain.fortune.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.entity.Fortune;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.repository.FortuneRepository;
import com.repl4y.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Redis의 모든 읽기·쓰기가 실패하는 상황
class FortuneServiceRedisOutageTest {

    private static final String KEY = "fortune:test";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final FortuneRequest request = mock(FortuneRequest.class, RETURNS_DEEP_STUBS);
    private final FortuneRepository fortuneRepository = mock(FortuneRepository.class);
    private final FortuneAsyncService fortuneAsyncService = mock(FortuneAsyncService.class);

    private StringRedisTemplate redisTemplate;
    private FortuneService fortuneService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ValueOperations<String, String> failingOperations = mock(ValueOperations.class, invocation -> {
            throw new QueryTimeoutException("Redis command timed out");
        });
        redisTemplate = mock(StringRedisTemplate.class);
        when(redisTemplate.opsForValue()).thenReturn(failingOperations);

        PromptBuilder promptBuilder = mock(PromptBuilder.class);
        when(promptBuilder.buildCacheKey(request)).thenReturn(KEY);

        fortuneService = new FortuneService(promptBuilder, fortuneRepository, redisTemplate, objectMapper,
                fortuneAsyncService, mock(FortuneCacheService.class));
    }

    @Test
    @DisplayName("저장된 결과는 DB에서 돌려준다")
    void startAnalysis_returnsStoredResultFromDatabase() throws Exception {
        String json = objectMapper.writeValueAsString(FortuneResponse.of(null, "CLAUDE", List.of()));
        when(fortuneRepository.findById(KEY))
                .thenReturn(Optional.of(Fortune.builder().cacheKey(KEY).resultJson(json).build()));

        assertThat(fortuneService.startAnalysis(request).getCacheSource()).isEqualTo("DB");
    }

    @Test
    @DisplayName("PENDING을 설정할 수 없으면 새 분석을 시작하지 않고 SRV002로 알린다")
    void startAnalysis_blocksNewAnalysisWhenPendingCannotBeSet() {
        when(fortuneRepository.findById(KEY)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> fortuneService.startAnalysis(request));

        assertThat(thrown).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) thrown).getErrorCode().getCode()).isEqualTo("SRV002");
        assertThat(((BusinessException) thrown).getErrorCode().getStatus().value()).isEqualTo(503);
        verify(fortuneAsyncService, never()).analyzeAsync(any(), any());
        // 늦게 실행될 수 있는 SET 뒤에 삭제 명령을 보낸다
        verify(redisTemplate).execute(any(RedisCallback.class));
    }
}
