package com.donggree.user.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.user.internal.presentation.dto.OnboardingRequest;
import com.donggree.user.internal.presentation.dto.ProfileCharacterRequest;
import com.donggree.user.internal.presentation.dto.UserInfoResponse;
import com.donggree.user.internal.presentation.dto.UserInfoUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "User", description = "사용자 정보 관리")
public interface UserApi {

    @Operation(
            summary = "온보딩 정보 저장",
            description = "카카오 로그인 후 최초 1회 회원 유형(STUDENT·STAFF·EXTERNAL)과 이름, 학생이면 학번을 입력받아 회원 정보를 완성한다."
                    + " 닉네임은 이름과 동일한 값으로 초기 설정된다. 교직원은 관리자 승인 대기로 시작한다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "온보딩 완료"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "학생 학번 누락(USER400_2)"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 회원"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "이미 온보딩 완료, 관리자의 학생 외 유형 선택")
    })
    ApiResponse<Void> completeOnboarding(@Parameter(hidden = true) Long memberId, OnboardingRequest request);

    @Operation(summary = "사용자 정보 조회", description = "로그인한 사용자의 학번, 이름, 닉네임, 인증 여부, 회원 유형, 교직원 승인·온보딩 여부를 조회한다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 회원")
    })
    ApiResponse<UserInfoResponse> getUserInfo(@Parameter(hidden = true) Long memberId);

    @Operation(
            summary = "사용자 정보 수정",
            description = "로그인한 사용자의 학번, 이름, 닉네임을 수정한다. 본인 인증 완료 후에는 닉네임만 변경 가능하다."
                    + " 외부인만 학생(학번 필수) 또는 교직원(승인 대기)으로 유형을 바꿀 수 있다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "학생 학번 누락(USER400_2)"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 회원"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "온보딩 미완료, 본인 인증 후 변경 불가, 회원 유형 변경 불가(USER409_5)")
    })
    ApiResponse<UserInfoResponse> updateUserInfo(
            @Parameter(hidden = true) Long memberId, UserInfoUpdateRequest request);

    @Operation(summary = "프로필 캐릭터 선택", description = "학생이 성장 단계별 캐릭터 가운데 하나를 고른다. 단계가 바뀌면 새 단계의 기본 캐릭터로 보인다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "저장 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "없는 캐릭터"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "403",
                description = "동국대 학생이 아님(USER403_2)"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 회원")
    })
    ApiResponse<Void> chooseProfileCharacter(@Parameter(hidden = true) Long memberId, ProfileCharacterRequest request);

    @Operation(
            summary = "회원 탈퇴",
            description = "로그인한 사용자의 계정을 탈퇴 처리한다. soft-delete 방식으로 처리되며, 동일 카카오 계정으로 재로그인 시 재활성화된다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "탈퇴 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "존재하지 않는 회원")
    })
    ApiResponse<Void> deleteUser(@Parameter(hidden = true) Long memberId);
}
