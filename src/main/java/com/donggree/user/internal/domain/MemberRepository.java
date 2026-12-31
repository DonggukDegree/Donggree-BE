package com.donggree.user.internal.domain;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(@Param("id") Long id);

    // 가입 안내 전용이다. 학번과 이름 일치는 계정 소유권을 증명하지 않는다.
    boolean existsByStudentIdAndNameAndOnboardedAtIsNotNull(String studentId, String name);

    boolean existsBySchoolEmailAndIdNot(String schoolEmail, Long id);

    Optional<Member> findByOauthId(String oauthId);

    @Modifying
    @Query(
            value = "UPDATE member SET oauth_id = NULL WHERE deleted_at IS NOT NULL AND oauth_id=:subject",
            nativeQuery = true)
    int releaseRetiredKakao(@Param("subject") String subject);

    /** 이 학번으로 PDF 본인 인증을 마친 다른 회원이 있는지. 인증 전 회원의 학번은 본인 것인지 알 수 없어 세지 않는다. */
    boolean existsByStudentIdAndIdentityVerifiedTrueAndIdNot(String studentId, Long id);

    /** 정지 확인용. 요청마다 불리므로 정지 종료 시각만 읽는다(탈퇴 회원은 조회되지 않음). */
    @Query("select m.suspendedUntil from Member m where m.id = :id")
    Optional<java.time.LocalDateTime> findSuspendedUntilById(@Param("id") Long id);

    /**
     * 관리자 회원 검색. 학번·이름·닉네임 부분 일치, 가입 최신순.
     *
     * @param suspendedOnly    true면 now 기준 정지 중인 회원만
     * @param staffPendingOnly true면 승인 대기 중인 교직원만
     */
    // PostgreSQL은 타입 없는 null 파라미터를 `is null`에서 판정하지 못하므로 문자열로 형변환한다.
    @Query("select m from Member m where (cast(:keyword as String) is null"
            + " or m.studentId like concat('%', cast(:keyword as String), '%')"
            + " or m.name like concat('%', cast(:keyword as String), '%')"
            + " or m.nickname like concat('%', cast(:keyword as String), '%'))"
            + " and (:suspendedOnly = false or m.suspendedUntil > :now)"
            + " and (:staffPendingOnly = false or (m.role = com.donggree.user.internal.domain.enums.Role.STAFF"
            + " and m.staffApprovedAt is null))")
    org.springframework.data.domain.Page<Member> search(
            @Param("keyword") String keyword,
            @Param("suspendedOnly") boolean suspendedOnly,
            @Param("now") java.time.LocalDateTime now,
            @Param("staffPendingOnly") boolean staffPendingOnly,
            org.springframework.data.domain.Pageable pageable);

    @Query(value = "SELECT * FROM member WHERE oauth_id = :oauthId", nativeQuery = true)
    Optional<Member> findByOauthIdIncludingDeleted(@Param("oauthId") String oauthId);

    /**
     * 탈퇴 시각이 cutoff 이전인 회원의 카카오 회원번호를 비식별 값(접두사 + 회원 ID)으로 바꾼다.
     * 이후 같은 카카오 계정은 새 회원으로 가입하며, 남은 신고·정지 기록은 누구의 것인지 알 수 없게 된다.
     * 탈퇴 회원은 삭제 제외 조건(@SQLRestriction)에 걸리므로 네이티브 쿼리를 쓴다.
     *
     * @return 바꾼 회원 수
     */
    @Modifying
    @Query(
            value = "UPDATE member SET oauth_id = '" + Member.WITHDRAWN_OAUTH_ID_PREFIX + "' || id"
                    + " WHERE deleted_at IS NOT NULL AND deleted_at < :cutoff"
                    + " AND oauth_id NOT LIKE '" + Member.WITHDRAWN_OAUTH_ID_PREFIX + "%'",
            nativeQuery = true)
    int anonymizeOauthIdsWithdrawnBefore(@Param("cutoff") LocalDateTime cutoff);
}
