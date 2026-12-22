package com.donggree.user.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.event.MemberWithdrawnEvent;
import com.donggree.user.internal.application.command.OnboardingCommand;
import com.donggree.user.internal.application.command.UpdateUserInfoCommand;
import com.donggree.user.internal.application.event.StaffApprovalRequestedEvent;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.application.readmodel.UserInfoReadModel;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.enums.MemberType;
import com.donggree.user.internal.domain.enums.Role;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserCommandServiceTest {

    @InjectMocks
    private UserCommandService userCommandService;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private SchoolEmailVerificationStore schoolEmailVerifications;

    @Mock
    private SchoolEmailMailQueue mailQueue;

    @Test
    void 온보딩을_완료하면_학번과_이름이_저장된다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));
        given(memberRepository.existsByStudentId("2023123456")).willReturn(false);

        userCommandService.completeOnboarding(
                memberId, new OnboardingCommand(MemberType.STUDENT, "2023123456", "하승연", null));

        assertThat(member.getStudentId()).isEqualTo("2023123456");
        assertThat(member.getName()).isEqualTo("하승연");
        assertThat(member.getNickname()).isEqualTo("하승연");
        assertThat(member.hasCompletedOnboarding()).isTrue();
    }

    @Test
    void 존재하지_않는_회원이면_MEMBER_NOT_FOUND_예외가_발생한다() {
        Long memberId = 999L;
        given(memberRepository.findById(memberId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userCommandService.completeOnboarding(
                        memberId, new OnboardingCommand(MemberType.STUDENT, "2023123456", "하승연", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(
                        ex -> assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.MEMBER_NOT_FOUND));
    }

    @Test
    void 이미_온보딩이_완료된_회원이면_ALREADY_ONBOARDED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.completeOnboarding(
                        memberId, new OnboardingCommand(MemberType.STUDENT, "2023999999", "홍길동", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(
                        ex -> assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.ALREADY_ONBOARDED));
    }

    @Test
    void 이미_사용_중인_학번이면_DUPLICATE_STUDENT_ID_예외가_발생한다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));
        given(memberRepository.existsByStudentId("2023123456")).willReturn(true);

        assertThatThrownBy(() -> userCommandService.completeOnboarding(
                        memberId, new OnboardingCommand(MemberType.STUDENT, "2023123456", "하승연", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex ->
                        assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.DUPLICATE_STUDENT_ID));
    }

    // --- updateUserInfo 테스트 ---

    @Test
    void 닉네임을_변경하면_수정된_프로필이_반환된다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, "2023123456", "하승연");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        UserInfoReadModel response = userCommandService.updateUserInfo(
                memberId, new UpdateUserInfoCommand(null, "2023123456", "하승연", "동동이", null));

        assertThat(response.nickname()).isEqualTo("동동이");
        assertThat(response.studentId()).isEqualTo("2023123456");
        assertThat(response.name()).isEqualTo("하승연");
        assertThat(response.identityVerified()).isFalse();
    }

    @Test
    void 수정_시_존재하지_않는_회원이면_MEMBER_NOT_FOUND_예외가_발생한다() {
        Long memberId = 999L;
        given(memberRepository.findById(memberId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, "2023123456", "하승연", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(
                        ex -> assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.MEMBER_NOT_FOUND));
    }

    @Test
    void 온보딩_미완료_상태에서_수정하면_NOT_ONBOARDED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, "2023123456", "하승연", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex -> assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.NOT_ONBOARDED));
    }

    @Test
    void 본인_인증_완료_후_학번_변경_시도하면_IDENTITY_ALREADY_VERIFIED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, "2023123456", "하승연");
        member.verifyIdentity();
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, "2023999999", "하승연", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex -> assertThat(((GeneralException) ex).getCode())
                        .isEqualTo(UserErrorCode.IDENTITY_ALREADY_VERIFIED));
    }

    @Test
    void 본인_인증_완료_후_이름_변경_시도하면_IDENTITY_ALREADY_VERIFIED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, "2023123456", "하승연");
        member.verifyIdentity();
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, "2023123456", "홍길동", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex -> assertThat(((GeneralException) ex).getCode())
                        .isEqualTo(UserErrorCode.IDENTITY_ALREADY_VERIFIED));
    }

    @Test
    void 수정_시_다른_회원과_학번이_중복되면_DUPLICATE_STUDENT_ID_예외가_발생한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, "2023123456", "하승연");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));
        given(memberRepository.existsByStudentIdAndIdNot("2023999999", memberId))
                .willReturn(true);

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, "2023999999", "하승연", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex ->
                        assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.DUPLICATE_STUDENT_ID));
    }

    // --- deleteUser 테스트 ---

    @Test
    void 정상_탈퇴_시_withdraw가_호출되고_이벤트가_발행된다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        ReflectionTestUtils.setField(member, "id", memberId);
        given(memberRepository.findByIdForUpdate(memberId)).willReturn(Optional.of(member));

        userCommandService.deleteUser(memberId);

        assertThat(member.isDeleted()).isTrue();
        assertThat(member.getRefreshToken()).isNull();
        assertThat(member.getStudentId()).isNull();
        verify(eventPublisher).publishEvent(new MemberWithdrawnEvent(memberId));
    }

    @Test
    void 탈퇴_시_존재하지_않는_회원이면_MEMBER_NOT_FOUND_예외가_발생한다() {
        Long memberId = 999L;
        given(memberRepository.findByIdForUpdate(memberId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userCommandService.deleteUser(memberId))
                .isInstanceOf(GeneralException.class)
                .satisfies(
                        ex -> assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.MEMBER_NOT_FOUND));
    }

    // --- 회원 유형 ---

    @Test
    void 교직원으로_온보딩하면_학번_없이_승인_대기로_저장되고_승인_요청_이벤트를_발행한다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        ReflectionTestUtils.setField(member, "id", memberId);
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        userCommandService.completeOnboarding(
                memberId, new OnboardingCommand(MemberType.STAFF, "2023123456", "김교수", " 컴퓨터·AI학부 "));

        assertThat(member.getRole()).isEqualTo(Role.STAFF);
        assertThat(member.getStudentId()).isNull();
        assertThat(member.isStaffApprovalPending()).isTrue();
        assertThat(member.getStaffDepartment()).isEqualTo("컴퓨터·AI학부");
        assertThat(member.hasCompletedOnboarding()).isTrue();
        verify(eventPublisher).publishEvent(new StaffApprovalRequestedEvent(memberId));
    }

    @Test
    void 외부인으로_온보딩하면_학번을_무시하고_이벤트를_발행하지_않는다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        userCommandService.completeOnboarding(
                memberId, new OnboardingCommand(MemberType.EXTERNAL, null, "방문자", "컴퓨터·AI학부"));

        assertThat(member.getRole()).isEqualTo(Role.EXTERNAL);
        assertThat(member.getStudentId()).isNull();
        assertThat(member.getStaffDepartment()).isNull();
        assertThat(member.hasCompletedOnboarding()).isTrue();
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void 학생으로_온보딩할_때_학번이_없으면_STUDENT_ID_REQUIRED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.completeOnboarding(
                        memberId, new OnboardingCommand(MemberType.STUDENT, " ", "하승연", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex ->
                        assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.STUDENT_ID_REQUIRED));
        assertThat(member.hasCompletedOnboarding()).isFalse();
    }

    @Test
    void 관리자가_학생_외_유형으로_온보딩하면_MEMBER_TYPE_CHANGE_NOT_ALLOWED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        ReflectionTestUtils.setField(member, "role", Role.SUPER_ADMIN);
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.completeOnboarding(
                        memberId, new OnboardingCommand(MemberType.EXTERNAL, null, "관리자", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex -> assertThat(((GeneralException) ex).getCode())
                        .isEqualTo(UserErrorCode.MEMBER_TYPE_CHANGE_NOT_ALLOWED));
    }

    @Test
    void 외부인은_학번을_입력해_학생으로_바꿀_수_있다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, MemberType.EXTERNAL, null, "방문자");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        UserInfoReadModel response = userCommandService.updateUserInfo(
                memberId, new UpdateUserInfoCommand(MemberType.STUDENT, "2023123456", "방문자", "방문자", null));

        assertThat(response.memberType()).isEqualTo(Role.STUDENT);
        assertThat(response.studentId()).isEqualTo("2023123456");
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void 외부인이_학번_없이_학생으로_바꾸면_STUDENT_ID_REQUIRED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, MemberType.EXTERNAL, null, "방문자");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(MemberType.STUDENT, null, "방문자", "방문자", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex ->
                        assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.STUDENT_ID_REQUIRED));
        assertThat(member.getRole()).isEqualTo(Role.EXTERNAL);
    }

    @Test
    void 외부인이_교직원으로_바꾸면_승인_대기가_되고_승인_요청_이벤트를_발행한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, MemberType.EXTERNAL, null, "방문자");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        UserInfoReadModel response = userCommandService.updateUserInfo(
                memberId, new UpdateUserInfoCommand(MemberType.STAFF, "2023123456", "방문자", "교직원", "법학과"));

        assertThat(response.memberType()).isEqualTo(Role.STAFF);
        assertThat(member.getStaffDepartment()).isEqualTo("법학과");
        assertThat(response.staffApproved()).isFalse();
        assertThat(response.studentId()).isNull();
        verify(eventPublisher).publishEvent(new StaffApprovalRequestedEvent(memberId));
    }

    @Test
    void 학생은_다른_유형으로_바꿀_수_없다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, "2023123456", "하승연");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(MemberType.EXTERNAL, null, "하승연", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex -> assertThat(((GeneralException) ex).getCode())
                        .isEqualTo(UserErrorCode.MEMBER_TYPE_CHANGE_NOT_ALLOWED));
    }

    @Test
    void 승인_대기_교직원도_학생으로_바꿀_수_없다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, MemberType.STAFF, null, "김교수");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(MemberType.STUDENT, "2023123456", "김교수", "교수", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex -> assertThat(((GeneralException) ex).getCode())
                        .isEqualTo(UserErrorCode.MEMBER_TYPE_CHANGE_NOT_ALLOWED));
    }

    @Test
    void 교직원은_학번_없이_프로필을_수정하고_보낸_학번은_무시한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, MemberType.STAFF, null, "김교수");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        UserInfoReadModel response = userCommandService.updateUserInfo(
                memberId, new UpdateUserInfoCommand(null, "2023123456", "김교수", "교수님", "다른학과"));

        assertThat(response.studentId()).isNull();
        assertThat(response.nickname()).isEqualTo("교수님");
        assertThat(member.getStaffDepartment()).isNull();
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void 학생이_학번을_비우면_STUDENT_ID_REQUIRED_예외가_발생한다() {
        Long memberId = 1L;
        Member member = createOnboardedMember(memberId, "2023123456", "하승연");
        given(memberRepository.findById(memberId)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, null, "하승연", "동동이", null)))
                .isInstanceOf(GeneralException.class)
                .satisfies(ex ->
                        assertThat(((GeneralException) ex).getCode()).isEqualTo(UserErrorCode.STUDENT_ID_REQUIRED));
    }

    /**
     * 온보딩이 완료된 Member를 생성하고 id를 설정한다 (JPA 영속화 없이 테스트용).
     */
    private Member createOnboardedMember(Long memberId, String studentId, String name) {
        return createOnboardedMember(memberId, MemberType.STUDENT, studentId, name);
    }

    private Member createOnboardedMember(Long memberId, MemberType type, String studentId, String name) {
        Member member = Member.registerKakaoMember("kakao-123", "alice@example.com");
        member.completeOnboarding(type, studentId, name, LocalDateTime.now());
        ReflectionTestUtils.setField(member, "id", memberId);
        return member;
    }
}
