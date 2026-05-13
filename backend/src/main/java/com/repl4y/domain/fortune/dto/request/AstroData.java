package com.repl4y.domain.fortune.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class AstroData {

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
