package com.repl4y.domain.fortune.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
// Redis 캐시 키 생성과 추후 Rate Limiting 설정을 위함
// 프론트 → 백엔드 요청 (사용자 입력 + astroData)
public class FortuneRequest {

    @Valid
    @NotNull(message = "사용자 정보는 필수입니다.")
    private UserInfo user;

    @Valid
    @NotNull(message = "천문 데이터는 필수입니다.")
    private AstroData astroData;

    @Getter
    @NoArgsConstructor
    public static class UserInfo {

        @NotBlank(message = "생년월일은 필수입니다.")
        @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "생년월일 형식은 yyyy-MM-dd 이어야 합니다.")
        private String birthDate;

        @Min(value = 0, message = "출생 시는 0 이상이어야 합니다.")
        @Max(value = 23, message = "출생 시는 23 이하여야 합니다.")
        private int birthHour;

        @Min(value = 0, message = "출생 분은 0 이상이어야 합니다.")
        @Max(value = 59, message = "출생 분은 59 이하여야 합니다.")
        private int birthMinute;

        @NotBlank(message = "성별은 필수입니다.")
        @Pattern(regexp = "^[MF]$", message = "성별은 M 또는 F 이어야 합니다.")
        private String gender;

        @Valid
        @NotNull(message = "출생지 정보는 필수입니다.")
        private BirthPlace birthPlace;
    }

    @Getter
    @NoArgsConstructor
    public static class BirthPlace {

        @NotNull(message = "위도는 필수입니다.")
        @DecimalMin(value = "-90.0", message = "위도는 -90 이상이어야 합니다.")
        @DecimalMax(value = "90.0", message = "위도는 90 이하여야 합니다.")
        private Double latitude;

        @NotNull(message = "경도는 필수입니다.")
        @DecimalMin(value = "-180.0", message = "경도는 -180 이상이어야 합니다.")
        @DecimalMax(value = "180.0", message = "경도는 180 이하여야 합니다.")
        private Double longitude;
    }

    @Getter
    @NoArgsConstructor
    public static class AstroData {

        @NotBlank(message = "사주팔자 데이터는 필수입니다.")
        @Size(max = 2000, message = "사주팔자 데이터는 2000자를 초과할 수 없습니다.")
        private String saju;

        @NotBlank(message = "자미두수 데이터는 필수입니다.")
        @Size(max = 2000, message = "자미두수 데이터는 2000자를 초과할 수 없습니다.")
        private String ziwei;

        @NotBlank(message = "출생차트 데이터는 필수입니다.")
        @Size(max = 2000, message = "출생차트 데이터는 2000자를 초과할 수 없습니다.")
        private String natal;
    }
}
