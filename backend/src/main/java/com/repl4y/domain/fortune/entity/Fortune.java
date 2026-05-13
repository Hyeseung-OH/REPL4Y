package com.repl4y.domain.fortune.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "fortune")
public class Fortune {

    @Id
    @Column(name = "cache_key", length = 100, nullable = false)
    private String cacheKey;

    @Column(name = "result_json", columnDefinition = "MEDIUMTEXT", nullable = false)
    private String resultJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public Fortune(String cacheKey, String resultJson, LocalDateTime createdAt) {
        this.cacheKey = cacheKey;
        this.resultJson = resultJson;
        this.createdAt = createdAt;
    }
}
