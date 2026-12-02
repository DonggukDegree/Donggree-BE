package com.donggree.user.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.enums.MemberType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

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
        given(memberRepository.findById(1L)).willReturn(Optional.of(external));

        service.verifyIdentityIfMatch(1L, "2026000001", "테스트");

        assertThat(external.isIdentityVerified()).isFalse();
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
