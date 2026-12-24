package com.donggree.user.internal.presentation.dto;

import com.donggree.user.internal.application.command.OnboardingCommand;
import com.donggree.user.internal.domain.enums.MemberType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 온보딩 요청. 학번은 STUDENT일 때만 필수이고(없으면 USER400_2), STAFF·EXTERNAL이면 무시한다. 담당 학과는 STAFF일 때만 저장한다. */
public record OnboardingRequest(
        @NotNull(message = "회원 유형은 필수입니다.") @Schema(example = "STUDENT") MemberType memberType,
        @Size(max = 10, message = "학번은 10자 이하여야 합니다.") @Schema(example = "2023123456", nullable = true)
                String studentId,
        @NotBlank(message = "이름은 필수입니다.") @Size(max = 5, message = "이름은 5자 이하여야 합니다.") @Schema(example = "동그리")
                String name,
        @Size(max = 100, message = "담당 학과는 100자 이하여야 합니다.") @Schema(example = "컴퓨터·AI학부", nullable = true)
                String staffDepartment) {

    public OnboardingCommand toCommand() {
        return new OnboardingCommand(memberType, studentId, name, staffDepartment);
    }
}
