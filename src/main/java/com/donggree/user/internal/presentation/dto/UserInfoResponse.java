package com.donggree.user.internal.presentation.dto;

import com.donggree.user.ProfileCharacter;
import com.donggree.user.internal.application.readmodel.UserInfoReadModel;

/**
 * GET/PATCH /api/users/me 응답 DTO. 학번·이름·닉네임·PDF 본인인증·학교 이메일 인증 여부와 회원 유형을 담는다.
 * 교직원·외부인은 학번이 null이다.
 *
 * @param memberType    STUDENT·STAFF·EXTERNAL·SUPER_ADMIN. 온보딩 전이면 STUDENT이므로 onboarded로 구분한다
 * @param staffApproved 관리자 승인을 받은 교직원인지(승인 대기 교직원은 false)
 * @param onboarded     온보딩을 마쳤는지
 * @param profileCharacter 회원이 고른 프로필 캐릭터. 고르지 않았으면 null이고, 지금 성장 단계와 다르면 화면이 기본값을 쓴다
 */
public record UserInfoResponse(
        String studentId,
        String name,
        String nickname,
        boolean identityVerified,
        boolean schoolEmailVerified,
        String memberType,
        boolean staffApproved,
        boolean onboarded,
        ProfileCharacter profileCharacter) {
    public static UserInfoResponse from(UserInfoReadModel projection) {
        return new UserInfoResponse(
                projection.studentId(),
                projection.name(),
                projection.nickname(),
                projection.identityVerified(),
                projection.schoolEmailVerified(),
                projection.memberType().name(),
                projection.staffApproved(),
                projection.onboarded(),
                projection.profileCharacter());
    }
}
