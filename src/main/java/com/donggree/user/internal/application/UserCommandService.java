package com.donggree.user.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.ProfileCharacter;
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
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사용자 정보 변경(Command) 응용 서비스.
 * 온보딩, 프로필 수정, 탈퇴 등 상태를 변경하는 유스케이스를 담당한다.
 */
@Service
@RequiredArgsConstructor
public class UserCommandService {

    private final MemberRepository memberRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SchoolEmailVerificationStore schoolEmailVerifications;
    private final SchoolEmailMailQueue mailQueue;

    /**
     * 온보딩을 완료하고 회원 유형·학번·이름을 설정한다.
     * 학생은 학번이 필수이고, 교직원·외부인은 학번을 저장하지 않는다. 학번 중복은 PDF 본인 인증 때 확인한다. 교직원은 담당 학과를 함께 저장하고 승인 대기로 시작하며 커밋 뒤 운영 알림을 보낸다.
     *
     * @param memberId 로그인한 회원 ID
     * @throws GeneralException 회원 미존재, 이미 온보딩 완료, 학생 학번 누락, 관리자의 학생 외 유형 선택 시
     */
    @Transactional
    public void completeOnboarding(Long memberId, OnboardingCommand command) {
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(UserErrorCode.MEMBER_NOT_FOUND));

        if (member.hasCompletedOnboarding()) {
            throw new GeneralException(UserErrorCode.ALREADY_ONBOARDED);
        }
        if (member.getRole() == Role.SUPER_ADMIN && command.memberType() != MemberType.STUDENT) {
            throw new GeneralException(UserErrorCode.MEMBER_TYPE_CHANGE_NOT_ALLOWED);
        }

        String studentId = null;
        if (command.memberType() == MemberType.STUDENT) {
            studentId = requireStudentId(command.studentId());
        }

        member.completeOnboarding(
                command.memberType(), studentId, command.name().trim(), LocalDateTime.now());
        if (command.memberType() == MemberType.STAFF) {
            member.assignStaffDepartment(command.staffDepartment());
        }
        publishIfStaffPending(member);
    }

    /**
     * 로그인한 회원의 프로필 정보를 수정한다. 외부인만 학생(학번 필수) 또는 교직원(승인 대기)으로 유형을 바꿀 수 있다.
     * 학생(SUPER_ADMIN 포함)은 학번이 필수이고, 교직원·외부인은 보낸 학번을 무시한다.
     *
     * @param memberId 로그인한 회원 ID
     * @return 수정된 프로필 정보
     * @throws GeneralException 회원 미존재, 온보딩 미완료, 유형 변경 불가, 학생 학번 누락, 본인 인증 후 변경 불가 시
     */
    @Transactional
    public UserInfoReadModel updateUserInfo(Long memberId, UpdateUserInfoCommand command) {
        String trimmedName = command.name().trim();
        String trimmedNickname = command.nickname().trim();

        // 본인 인증과 동시에 들어와도 인증 여부를 확인한 뒤에만 학번과 이름을 바꾸도록 회원 행을 잠근다.
        Member member = memberRepository
                .findByIdForUpdate(memberId)
                .orElseThrow(() -> new GeneralException(UserErrorCode.MEMBER_NOT_FOUND));

        if (!member.hasCompletedOnboarding()) {
            throw new GeneralException(UserErrorCode.NOT_ONBOARDED);
        }
        if (!member.canChangeMemberTypeTo(command.memberType())) {
            throw new GeneralException(UserErrorCode.MEMBER_TYPE_CHANGE_NOT_ALLOWED);
        }
        boolean typeChanged = member.isMemberTypeChange(command.memberType());
        boolean student = typeChanged
                ? command.memberType() == MemberType.STUDENT
                : member.getRole().isDonggukStudent();

        String studentId = null;
        if (student) {
            studentId = requireStudentId(command.studentId());
            if (member.isIdentityVerified()
                    && (!studentId.equals(member.getStudentId()) || !trimmedName.equals(member.getName()))) {
                throw new GeneralException(UserErrorCode.IDENTITY_ALREADY_VERIFIED);
            }
        }

        member.updateProfile(command.memberType(), studentId, trimmedName, trimmedNickname);
        if (typeChanged) {
            if (command.memberType() == MemberType.STAFF) {
                member.assignStaffDepartment(command.staffDepartment());
            }
            publishIfStaffPending(member);
        }

        return UserInfoReadModel.from(member);
    }

    /**
     * 학생의 프로필 캐릭터를 저장한다. 지금 성장 단계의 캐릭터인지는 보여줄 때 {@link ProfileCharacter#of}로 맞춘다.
     *
     * @throws GeneralException 회원 미존재, 동국대 학생이 아닌 경우
     */
    @Transactional
    public void chooseProfileCharacter(Long memberId, ProfileCharacter character) {
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(UserErrorCode.MEMBER_NOT_FOUND));
        if (!member.isDonggukStudent()) {
            throw new GeneralException(UserErrorCode.DONGGUK_STUDENT_ONLY);
        }
        member.chooseProfileCharacter(character);
    }

    /**
     * 회원 탈퇴를 처리한다.
     * 회원의 soft-delete를 수행하고 MemberWithdrawnEvent를 발행한다.
     *
     * @param memberId 로그인한 회원 ID
     * @throws GeneralException 회원 미존재 시
     */
    @Transactional
    public void deleteUser(Long memberId) {
        Member member = memberRepository
                .findByIdForUpdate(memberId)
                .orElseThrow(() -> new GeneralException(UserErrorCode.MEMBER_NOT_FOUND));

        schoolEmailVerifications.deleteById(memberId);
        mailQueue.cancel(memberId);
        member.withdraw();

        eventPublisher.publishEvent(new MemberWithdrawnEvent(memberId));
    }

    private static String requireStudentId(String studentId) {
        if (studentId == null || studentId.isBlank()) {
            throw new GeneralException(UserErrorCode.STUDENT_ID_REQUIRED);
        }
        return studentId.trim();
    }

    private void publishIfStaffPending(Member member) {
        if (member.isStaffApprovalPending()) {
            eventPublisher.publishEvent(new StaffApprovalRequestedEvent(member.getId()));
        }
    }
}
