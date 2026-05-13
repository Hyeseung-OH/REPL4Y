package com.repl4y.domain.fortune.service;

import com.repl4y.domain.fortune.entity.Fortune;
import com.repl4y.domain.fortune.repository.FortuneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FortunePersistenceService {

    private final FortuneRepository fortuneRepository;

    @Retryable(
            includes = Exception.class,
            excludes = DataIntegrityViolationException.class,
            maxRetries = 3,
            delay = 500,
            multiplier = 2.0
    )
    public void save(Fortune fortune) {
        fortuneRepository.save(fortune);
        log.info("DB 저장 완료. cacheKey={}", fortune.getCacheKey());
    }
}
