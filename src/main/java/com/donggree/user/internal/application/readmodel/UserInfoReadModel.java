package com.donggree.user.internal.application.readmodel;

import com.donggree.user.ProfileCharacter;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.enums.Role;

/**
 * 회원 정보 조회(읽기) 모델. 응용 계층이 반환하며, 컨트롤러가 응답 DTO로 매핑한다.
 *
 * @param memberType    회원 유형(역할). 온보딩 전이면 기본값 STUDENT라 onboarded로 구분한다
 * @param staffApproved 관리자 승인을 받은 교직원인지
 * @param onboarded     온보딩을 마쳤는지
 * @param profileCharacter 회원이 고른 프로필 캐릭터. 고르지 않았으면 null
 */
public record UserInfoReadModel(
        String studentId,
        String name,
        String nickname,
        boolean identityVerified,
        boolean schoolEmailVerified,
        Role memberType,
        boolean staffApproved,
        boolean onboarded,
        ProfileCharacter profileCharacter) {
    public static UserInfoReadModel from(Member member) {
        return new UserInfoReadModel(
                member.getStudentId(),
                member.getName(),
                member.getNickname(),
                member.isIdentityVerified(),
                member.isSchoolEmailVerified(),
                member.getRole(),
                member.isApprovedStaff(),
                member.hasCompletedOnboarding(),
                member.getProfileCharacter());
    }
}
