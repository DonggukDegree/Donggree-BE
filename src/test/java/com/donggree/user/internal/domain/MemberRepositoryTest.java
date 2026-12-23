package com.donggree.user.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.user.internal.domain.enums.MemberType;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

// QueryDslConfig는 CourseClassificationRepository의 QueryDSL 커스텀 구현(JPAQueryFactory 의존)을
// @DataJpaTest 컨텍스트에 제공하기 위해 import한다. (Spring Data가 전체 리포지토리를 초기화하므로 필요)
@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class})
class MemberRepositoryTest {

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 카카오_oauth_id로_회원을_조회한다() {
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        memberRepository.save(member);

        var foundMember = memberRepository.findByOauthId("kakao-123");

        assertThat(foundMember).isPresent();
        assertThat(foundMember.get().getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    void 인증_전에는_같은_학번을_허용하고_본인_인증한_다른_회원만_찾는다() {
        Member verified = student("kakao-1");
        verified.verifyIdentity();
        memberRepository.saveAndFlush(verified);
        Member unverified = memberRepository.saveAndFlush(student("kakao-2"));

        assertThat(memberRepository.existsByStudentIdAndIdentityVerifiedTrueAndIdNot("2023123456", unverified.getId()))
                .isTrue();
        assertThat(memberRepository.existsByStudentIdAndIdentityVerifiedTrueAndIdNot("2023123456", verified.getId()))
                .isFalse();
    }

    @Test
    void 같은_학번으로_두_회원이_본인_인증하면_DB가_막는다() {
        Member first = student("kakao-1");
        first.verifyIdentity();
        memberRepository.saveAndFlush(first);
        Member second = memberRepository.saveAndFlush(student("kakao-2"));

        second.verifyIdentity();

        assertThatThrownBy(memberRepository::flush).isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Member student(String oauthId) {
        Member member = Member.registerKakaoMember(oauthId, oauthId + "@example.com");
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        return member;
    }

    // --- soft-delete 필터링 테스트 ---

    @Test
    void 탈퇴한_회원은_findByOauthId로_조회되지_않는다() {
        Member member = Member.registerKakaoMember("kakao-deleted", "deleted@example.com");
        memberRepository.save(member);
        member.withdraw();
        memberRepository.flush();
        entityManager.clear();

        var result = memberRepository.findByOauthId("kakao-deleted");

        assertThat(result).isEmpty();
    }

    @Test
    void 탈퇴한_회원은_findById로_조회되지_않는다() {
        Member member = Member.registerKakaoMember("kakao-deleted", "deleted@example.com");
        memberRepository.save(member);
        Long memberId = member.getId();
        member.withdraw();
        memberRepository.flush();
        entityManager.clear();

        var result = memberRepository.findById(memberId);

        assertThat(result).isEmpty();
    }

    @Test
    void findByOauthIdIncludingDeleted로_탈퇴한_회원을_조회할_수_있다() {
        Member member = Member.registerKakaoMember("kakao-deleted", "deleted@example.com");
        memberRepository.save(member);
        member.withdraw();
        memberRepository.flush();
        entityManager.clear();

        var result = memberRepository.findByOauthIdIncludingDeleted("kakao-deleted");

        assertThat(result).isPresent();
        assertThat(result.get().isDeleted()).isTrue();
    }

    @Test
    void 탈퇴_1년이_지난_회원만_카카오_회원번호를_비식별_값으로_바꾼다() {
        Member old = memberRepository.save(Member.registerKakaoMember("kakao-old", "old@example.com"));
        Member recent = memberRepository.save(Member.registerKakaoMember("kakao-recent", "recent@example.com"));
        Member active = memberRepository.save(Member.registerKakaoMember("kakao-active", "active@example.com"));
        old.withdraw();
        recent.withdraw();
        memberRepository.flush();
        LocalDateTime now = LocalDateTime.now();
        entityManager
                .createNativeQuery("UPDATE member SET deleted_at = :deletedAt WHERE id = :id")
                .setParameter("deletedAt", now.minusYears(1).minusDays(1))
                .setParameter("id", old.getId())
                .executeUpdate();
        entityManager.clear();

        int changed = memberRepository.anonymizeOauthIdsWithdrawnBefore(now.minusYears(1));
        int again = memberRepository.anonymizeOauthIdsWithdrawnBefore(now.minusYears(1));
        entityManager.clear();

        assertThat(changed).isEqualTo(1);
        assertThat(again).isZero();
        assertThat(memberRepository.findByOauthIdIncludingDeleted("kakao-old")).isEmpty();
        assertThat(memberRepository.findByOauthIdIncludingDeleted(Member.WITHDRAWN_OAUTH_ID_PREFIX + old.getId()))
                .isPresent();
        assertThat(memberRepository.findByOauthIdIncludingDeleted("kakao-recent"))
                .isPresent();
        assertThat(memberRepository.findByOauthId("kakao-active")).isPresent();
        assertThat(active.getId()).isNotNull();
    }

    @Test
    void 탈퇴하면_이메일이_비워진_채로_저장된다() {
        Member member = memberRepository.save(Member.registerKakaoMember("kakao-gone", "gone@example.com"));
        member.withdraw();
        memberRepository.flush();
        entityManager.clear();

        var found = memberRepository.findByOauthIdIncludingDeleted("kakao-gone");

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isNull();
    }

    @Autowired
    private MemberSuspensionRepository suspensionRepository;

    @Test
    void 정지_종료_시각만_읽고_검색은_학번_이름_닉네임_부분_일치로_최신순이다() {
        Member alice = Member.registerKakaoMember("kakao-alice", "alice@example.com");
        alice.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        Member bob = Member.registerKakaoMember("kakao-bob", "bob@example.com");
        bob.completeOnboarding(MemberType.STUDENT, "2024000001", "김아코", LocalDateTime.now());
        memberRepository.save(alice);
        memberRepository.save(bob);
        java.time.LocalDateTime until = java.time.LocalDateTime.of(2026, 12, 1, 9, 0);
        alice.suspendUntil(until);
        memberRepository.flush();
        entityManager.clear();

        assertThat(memberRepository.findSuspendedUntilById(alice.getId())).contains(until);
        assertThat(memberRepository.findSuspendedUntilById(bob.getId())).isEmpty();
        var byStudentId = memberRepository.search(
                "2023",
                false,
                java.time.LocalDateTime.now(),
                false,
                org.springframework.data.domain.PageRequest.of(
                        0,
                        20,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "id")));
        assertThat(byStudentId.getContent()).extracting(Member::getId).containsExactly(alice.getId());
        var all = memberRepository.search(
                null,
                false,
                java.time.LocalDateTime.now(),
                false,
                org.springframework.data.domain.PageRequest.of(
                        0,
                        20,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "id")));
        assertThat(all.getContent()).extracting(Member::getId).containsExactly(bob.getId(), alice.getId());
        assertThat(memberRepository
                        .search(
                                "아코",
                                false,
                                java.time.LocalDateTime.now(),
                                false,
                                org.springframework.data.domain.PageRequest.of(0, 20))
                        .getContent())
                .extracting(Member::getId)
                .containsExactly(bob.getId());

        // 정지 중 필터는 기준 시각보다 종료 시각이 늦은 회원만. 종료 시각이 지나면 빠진다.
        var page = org.springframework.data.domain.PageRequest.of(0, 20);
        assertThat(memberRepository
                        .search(null, true, until.minusDays(1), false, page)
                        .getContent())
                .extracting(Member::getId)
                .containsExactly(alice.getId());
        assertThat(memberRepository.search(null, true, until, false, page).getContent())
                .isEmpty();
    }

    @Test
    void 승인_대기_교직원_필터는_승인_전_교직원만_찾고_새_칼럼을_저장한다() {
        Member student = Member.registerKakaoMember("kakao-student", "student@example.com");
        student.completeOnboarding(MemberType.STUDENT, "2023123456", "학생", LocalDateTime.now());
        Member pending = Member.registerKakaoMember("kakao-pending", "pending@example.com");
        pending.completeOnboarding(MemberType.STAFF, null, "대기", LocalDateTime.now());
        Member approved = Member.registerKakaoMember("kakao-approved", "approved@example.com");
        approved.completeOnboarding(MemberType.STAFF, null, "승인", LocalDateTime.now());
        approved.approveStaff(LocalDateTime.now());
        Member external = Member.registerKakaoMember("kakao-external", "external@example.com");
        external.completeOnboarding(MemberType.EXTERNAL, null, "외부", LocalDateTime.now());
        memberRepository.saveAll(java.util.List.of(student, pending, approved, external));
        memberRepository.flush();
        entityManager.clear();

        var page = org.springframework.data.domain.PageRequest.of(0, 20);
        assertThat(memberRepository
                        .search(null, false, LocalDateTime.now(), true, page)
                        .getContent())
                .extracting(Member::getId)
                .containsExactly(pending.getId());
        Member reloaded = memberRepository.findById(approved.getId()).orElseThrow();
        assertThat(reloaded.isApprovedStaff()).isTrue();
        assertThat(reloaded.getOnboardedAt()).isNotNull();
        assertThat(reloaded.getRole()).isEqualTo(com.donggree.user.internal.domain.enums.Role.STAFF);
        assertThat(memberRepository.findById(external.getId()).orElseThrow().getRole())
                .isEqualTo(com.donggree.user.internal.domain.enums.Role.EXTERNAL);
    }

    @Test
    void 장소_신고_정지_횟수를_회원별로_센다() {
        Member alice = memberRepository.save(Member.registerKakaoMember("kakao-alice", "alice@example.com"));
        java.time.LocalDateTime now = java.time.LocalDateTime.of(2026, 11, 13, 9, 0);
        suspensionRepository.save(MemberSuspension.start(
                alice.getId(),
                3,
                com.donggree.user.SuspensionSource.REPORT,
                com.donggree.user.ReportTargetType.PLACE,
                1L,
                null,
                99L,
                now));
        suspensionRepository.save(MemberSuspension.start(
                alice.getId(),
                3,
                com.donggree.user.SuspensionSource.REPORT,
                com.donggree.user.ReportTargetType.REVIEW,
                2L,
                null,
                99L,
                now));
        suspensionRepository.save(MemberSuspension.start(
                alice.getId(), 3, com.donggree.user.SuspensionSource.ADMIN, null, null, null, 99L, now));
        entityManager.flush();

        assertThat(suspensionRepository.countByMemberIdsAndReportType(
                        java.util.List.of(alice.getId()), com.donggree.user.ReportTargetType.PLACE))
                .singleElement()
                .satisfies(row -> assertThat(row[1]).isEqualTo(1L));
        assertThat(suspensionRepository.findByMemberIdOrderByIdDesc(alice.getId()))
                .hasSize(3);
    }
}
