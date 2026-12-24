package com.donggree.user.internal.presentation.dto;

import com.donggree.user.internal.application.command.UpdateUserInfoCommand;
import com.donggree.user.internal.domain.enums.MemberType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 프로필 수정 요청. 학번은 동국대 학생(SUPER_ADMIN 포함, 외부인→학생 변경 포함)이면 필수이고(없으면 USER400_2),
 * 교직원·외부인이면 무시한다. memberType이 null이거나 지금과 같으면 유형을 유지한다.
 * 담당 학과는 외부인이 교직원으로 바꿀 때만 저장한다.
 */
public record UserInfoUpdateRequest(
        @Size(max = 10, message = "학번은 10자 이하여야 합니다.") @Schema(example = "2023123456", nullable = true)
                String studentId,
        @NotBlank(message = "이름은 필수입니다.") @Size(max = 5, message = "이름은 5자 이하여야 합니다.") @Schema(example = "하승연")
                String name,
        @NotBlank(message = "닉네임은 필수입니다.") @Size(max = 8, message = "닉네임은 8자 이하여야 합니다.") @Schema(example = "동그리")
                String nickname,
        @Schema(example = "STUDENT", nullable = true) MemberType memberType,
        @Size(max = 100, message = "담당 학과는 100자 이하여야 합니다.") @Schema(example = "컴퓨터·AI학부", nullable = true)
                String staffDepartment) {

    public UpdateUserInfoCommand toCommand() {
        return new UpdateUserInfoCommand(memberType, studentId, name, nickname, staffDepartment);
    }
}
