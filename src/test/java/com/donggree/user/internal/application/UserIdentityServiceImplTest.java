package com.donggree.user.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.enums.MemberType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class UserIdentityServiceImplTest {

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final UserIdentityServiceImpl service = new UserIdentityServiceImpl(memberRepository);

    @Test
    void 학생은_PDF_학번과_이름이_같아야_통과하고_다르면_USER403_1이다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member(MemberType.STUDENT)));

        service.validatePdfOwner(1L, "2026000001", "테스트");

        assertError(() -> service.validatePdfOwner(1L, "2026000002", "테스트"), UserErrorCode.PDF_OWNER_MISMATCH);
    }

    @Test
    void 교직원_외부인_온보딩_전_회원은_본인_확인을_건너뛰지_않고_USER403_2로_막는다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member(MemberType.STAFF)));
        given(memberRepository.findById(2L)).willReturn(Optional.of(member(MemberType.EXTERNAL)));
        given(memberRepository.findById(3L))
                .willReturn(Optional.of(Member.registerKakaoMember("oauth", "test@example.invalid")));

        for (Long memberId : new Long[] {1L, 2L, 3L}) {
            assertError(
                    () -> service.validatePdfOwner(memberId, "2026000001", "테스트"), UserErrorCode.DONGGUK_STUDENT_ONLY);
        }
    }

    @Test
    void 학생이_아니면_본인_인증_처리를_하지_않는다() {
        Member external = member(MemberType.EXTERNAL);
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(external));

        service.verifyIdentityIfMatch(1L, "2026000001", "테스트");

        assertThat(external.isIdentityVerified()).isFalse();
    }

    @Test
    void 다른_회원이_본인_인증한_학번이면_업로드와_인증을_USER409_2로_막는다() {
        Member student = member(MemberType.STUDENT);
        ReflectionTestUtils.setField(student, "id", 1L);
        given(memberRepository.findById(1L)).willReturn(Optional.of(student));
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(student));
        given(memberRepository.existsByStudentIdAndIdentityVerifiedTrueAndIdNot("2026000001", 1L))
                .willReturn(true);

        assertError(() -> service.validatePdfOwner(1L, "2026000001", "테스트"), UserErrorCode.DUPLICATE_STUDENT_ID);
        assertError(() -> service.verifyIdentityIfMatch(1L, "2026000001", "테스트"), UserErrorCode.DUPLICATE_STUDENT_ID);
        assertThat(student.isIdentityVerified()).isFalse();
    }

    @Test
    void 동시에_인증해_DB_제약에_걸리면_USER409_2로_바꾼다() {
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member(MemberType.STUDENT)));
        willThrow(new DataIntegrityViolationException("duplicate"))
                .given(memberRepository)
                .flush();

        assertError(() -> service.verifyIdentityIfMatch(1L, "2026000001", "테스트"), UserErrorCode.DUPLICATE_STUDENT_ID);
    }

    @Test
    void 이미_인증한_회원은_다시_올려도_중복을_확인하지_않는다() {
        Member student = member(MemberType.STUDENT);
        student.verifyIdentity();
        given(memberRepository.findById(1L)).willReturn(Optional.of(student));
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(student));

        service.validatePdfOwner(1L, "2026000001", "테스트");
        service.verifyIdentityIfMatch(1L, "2026000001", "테스트");

        then(memberRepository).should(never()).flush();
    }

    private static Member member(MemberType type) {
        Member member = Member.registerKakaoMember("oauth", "test@example.invalid");
        member.completeOnboarding(type, type == MemberType.STUDENT ? "2026000001" : null, "테스트", LocalDateTime.now());
        return member;
    }

    private static void assertError(Runnable action, UserErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOf(GeneralException.class).satisfies(error -> assertThat(
                        ((GeneralException) error).getCode())
                .isEqualTo(code));
    }
}
