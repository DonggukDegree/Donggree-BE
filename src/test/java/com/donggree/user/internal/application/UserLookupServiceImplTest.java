package com.donggree.user.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.MemberProfile;
import com.donggree.user.WriteAccess;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.SchoolEmailAddress;
import com.donggree.user.internal.domain.enums.MemberType;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class UserLookupServiceImplTest {

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final UserLookupServiceImpl service = new UserLookupServiceImpl(memberRepository);

    @Test
    void 인증한_학생과_승인된_교직원만_동글맵에_쓸_수_있다() {
        Member pdfVerified = onboarded();
        pdfVerified.verifyIdentity();
        Member emailVerified = onboarded();
        emailVerified.verifySchoolEmail(SchoolEmailAddress.fromLocalPart("student"), LocalDateTime.now());
        Member approvedStaff = onboarded(MemberType.STAFF);
        approvedStaff.approveStaff(LocalDateTime.now());
        given(memberRepository.findById(1L)).willReturn(Optional.of(pdfVerified));
        given(memberRepository.findById(2L)).willReturn(Optional.of(emailVerified));
        given(memberRepository.findById(3L)).willReturn(Optional.of(approvedStaff));

        assertThat(service.findWriteAccess(1L)).isEqualTo(WriteAccess.ALLOWED);
        assertThat(service.findWriteAccess(2L)).isEqualTo(WriteAccess.ALLOWED);
        assertThat(service.findWriteAccess(3L)).isEqualTo(WriteAccess.ALLOWED);
    }

    @Test
    void 미인증_학생_승인_대기_교직원_외부인_없는_회원은_쓸_수_없다() {
        Member verifiedExternal = onboarded(MemberType.EXTERNAL);
        verifiedExternal.verifyIdentity();
        given(memberRepository.findById(1L)).willReturn(Optional.of(onboarded()));
        given(memberRepository.findById(2L)).willReturn(Optional.of(onboarded(MemberType.STAFF)));
        given(memberRepository.findById(3L)).willReturn(Optional.of(verifiedExternal));
        given(memberRepository.findById(4L)).willReturn(Optional.empty());

        assertThat(service.findWriteAccess(1L)).isEqualTo(WriteAccess.STUDENT_VERIFICATION_REQUIRED);
        assertThat(service.findWriteAccess(2L)).isEqualTo(WriteAccess.STAFF_APPROVAL_PENDING);
        assertThat(service.findWriteAccess(3L)).isEqualTo(WriteAccess.READ_ONLY);
        assertThat(service.findWriteAccess(4L)).isEqualTo(WriteAccess.READ_ONLY);
    }

    @Test
    void 온보딩한_학생만_동국대_학생_기능을_쓰고_나머지는_USER403_2로_막는다() {
        Member staff = onboarded(MemberType.STAFF);
        staff.approveStaff(LocalDateTime.now());
        given(memberRepository.findById(1L)).willReturn(Optional.of(onboarded()));
        given(memberRepository.findById(2L)).willReturn(Optional.of(staff));
        given(memberRepository.findById(3L)).willReturn(Optional.of(onboarded(MemberType.EXTERNAL)));
        given(memberRepository.findById(4L))
                .willReturn(Optional.of(Member.registerKakaoMember("oauth", "test@example.invalid")));

        assertThat(service.isDonggukStudent(1L)).isTrue();
        service.requireDonggukStudent(1L);
        for (Long memberId : List.of(2L, 3L, 4L)) {
            assertThat(service.isDonggukStudent(memberId)).isFalse();
            assertThatThrownBy(() -> service.requireDonggukStudent(memberId))
                    .isInstanceOf(GeneralException.class)
                    .satisfies(ex -> assertThat(((GeneralException) ex).getCode())
                            .isEqualTo(UserErrorCode.DONGGUK_STUDENT_ONLY));
        }
    }

    @Test
    void 회원_표시_정보는_조회된_활동_회원만_ID별로_돌려준다() {
        Member member = onboarded();
        ReflectionTestUtils.setField(member, "id", 1L);
        given(memberRepository.findAllById(List.of(1L, 2L))).willReturn(List.of(member));

        Map<Long, MemberProfile> profiles = service.findProfiles(Arrays.asList(1L, null, 2L, 1L));

        assertThat(profiles).containsOnlyKeys(1L);
        assertThat(profiles.get(1L)).isEqualTo(new MemberProfile(1L, "테스트", null, false, null));
        assertThat(service.findProfiles(Arrays.asList((Long) null))).isEmpty();
        verify(memberRepository, never()).findAllById(List.of());
    }

    @Test
    void 승인된_교직원_작성자에게만_교직원_배지를_붙인다() {
        Member approved = onboarded(MemberType.STAFF);
        approved.approveStaff(LocalDateTime.now());
        ReflectionTestUtils.setField(approved, "id", 1L);
        Member pending = onboarded(MemberType.STAFF);
        ReflectionTestUtils.setField(pending, "id", 2L);
        given(memberRepository.findAllById(List.of(1L, 2L))).willReturn(List.of(approved, pending));

        Map<Long, MemberProfile> profiles = service.findProfiles(List.of(1L, 2L));

        assertThat(profiles.get(1L).staff()).isTrue();
        assertThat(profiles.get(2L).staff()).isFalse();
    }

    @Test
    void 동아리_쓰기는_인증한_동국대_학생만_되고_교직원_외부인은_인증_표시가_있어도_막는다() {
        Member verifiedStudent = onboarded();
        verifiedStudent.verifyIdentity();
        Member approvedStaff = onboarded(MemberType.STAFF);
        approvedStaff.approveStaff(LocalDateTime.now());
        approvedStaff.verifyIdentity();
        Member verifiedExternal = onboarded(MemberType.EXTERNAL);
        verifiedExternal.verifyIdentity();
        given(memberRepository.findById(1L)).willReturn(Optional.of(verifiedStudent));
        given(memberRepository.findById(2L)).willReturn(Optional.of(approvedStaff));
        given(memberRepository.findById(3L)).willReturn(Optional.of(verifiedExternal));
        given(memberRepository.findById(4L)).willReturn(Optional.of(onboarded()));
        given(memberRepository.findById(5L)).willReturn(Optional.empty());

        assertThat(service.isStudentVerified(1L)).isTrue();
        assertThat(service.isStudentVerified(2L)).isFalse();
        assertThat(service.isStudentVerified(3L)).isFalse();
        assertThat(service.isStudentVerified(4L)).isFalse();
        assertThat(service.isStudentVerified(5L)).isFalse();
    }

    @Test
    void 학번_앞_네_자리로_입학년도를_읽고_학번이_없으면_비운다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(onboarded()));
        given(memberRepository.findById(2L)).willReturn(Optional.of(onboarded(MemberType.EXTERNAL)));
        given(memberRepository.findById(3L)).willReturn(Optional.empty());

        assertThat(service.findAdmissionYear(1L)).contains(2026);
        assertThat(service.findAdmissionYear(2L)).isEmpty();
        assertThat(service.findAdmissionYear(3L)).isEmpty();
    }

    private static Member onboarded() {
        return onboarded(MemberType.STUDENT);
    }

    private static Member onboarded(MemberType type) {
        Member member = Member.registerKakaoMember("oauth", "test@example.invalid");
        member.completeOnboarding(type, type == MemberType.STUDENT ? "2026000001" : null, "테스트", LocalDateTime.now());
        return member;
    }
}
