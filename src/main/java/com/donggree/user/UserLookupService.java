package com.donggree.user;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * 다른 모듈에서 회원 상태를 조회하기 위한 공개 인터페이스.
 * place 모듈이 장소 등록 등 쓰기 권한을 판단하고 등록자·작성자 닉네임·교직원 배지를 표시할 때,
 * transcript·graduation 모듈이 동국대 학생 전용 기능을 막을 때 사용한다.
 */
public interface UserLookupService {

    /**
     * 동글맵 쓰기 권한을 판정한다. 회원이 없거나 탈퇴한 경우 {@link WriteAccess#READ_ONLY}를 반환한다.
     *
     * @param memberId 확인할 회원 ID
     */
    WriteAccess findWriteAccess(Long memberId);

    /**
     * 동국대 학생(SUPER_ADMIN 포함)이면서 PDF 본인인증 또는 학교 이메일 인증을 완료한 회원인지 확인한다(동아리 쓰기 권한).
     * 교직원(승인 여부 무관)·외부인은 동아리를 읽기만 하므로 false다. 회원이 없거나 탈퇴한 경우 false를 반환한다.
     *
     * @param memberId 확인할 회원 ID
     */
    boolean isStudentVerified(Long memberId);

    /**
     * 온보딩을 마친 동국대 학생(SUPER_ADMIN 포함)인지 확인한다. 회원이 없거나 탈퇴한 경우 false를 반환한다.
     *
     * @param memberId 확인할 회원 ID
     */
    boolean isDonggukStudent(Long memberId);

    /**
     * 동국대 학생 전용 기능(졸업 판정·성적표·학업정보)의 입구에서 호출한다. 학생이 아니면 403(USER403_2)을 던진다.
     *
     * @param memberId 확인할 회원 ID
     * @throws com.donggree.global.apiPayload.exception.GeneralException 동국대 학생이 아닌 경우
     */
    void requireDonggukStudent(Long memberId);

    /**
     * 학번 앞 네 자리로 입학년도를 읽는다. 회원이 직접 입력한 학번이라 본인 인증 전에는 실제와 다를 수 있다.
     * 학번이 없는 회원과 탈퇴한 회원은 빈 Optional을 반환한다.
     *
     * @param memberId 확인할 회원 ID
     */
    Optional<Integer> findAdmissionYear(Long memberId);

    /**
     * 회원 표시 정보를 한 번에 조회한다. 탈퇴했거나 없는 회원은 결과에 넣지 않으며,
     * 호출 측은 빠진 회원을 "탈퇴한 회원"으로 표시한다. null ID는 무시한다.
     *
     * @param memberIds 조회할 회원 ID 목록
     * @return 회원 ID별 표시 정보
     */
    Map<Long, MemberProfile> findProfiles(Collection<Long> memberIds);
}
