package com.donggree.user.internal.domain;

import com.donggree.global.entity.BaseEntity;
import com.donggree.user.internal.domain.enums.MemberType;
import com.donggree.user.internal.domain.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "member")
@SQLRestriction("deleted_at IS NULL")
// 로그인 토큰·PDF 본인 인증과 동시에 저장해도 학교 이메일 인증 값을 덮어쓰지 않는다.
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 직접 입력한 학번. PDF 본인 인증을 마친 회원끼리만 겹칠 수 없다(부분 유니크 인덱스). */
    @Column(name = "student_id", length = 10)
    private String studentId;

    @Column(length = 5)
    private String name;

    @Column(length = 8)
    private String nickname;

    /** 카카오 계정 이메일. 연결 해제와 탈퇴 시 비운다. */
    @Column(length = 50)
    private String email;

    /** 카카오 회원번호. 탈퇴 후 1년간 재가입 시 정지 유지를 위해 보관하고, 이후 {@link #WITHDRAWN_OAUTH_ID_PREFIX} 값으로 바꾼다. */
    @Column(name = "oauth_id", unique = true, length = 255)
    private String oauthId;

    @Column(name = "profile_url", length = 512)
    private String profileUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "refresh_token", length = 1024)
    private String refreshToken;

    @Column(name = "identity_verified", nullable = false)
    private boolean identityVerified;

    @Column(name = "school_email", unique = true, length = 74)
    private String schoolEmail;

    @Column(name = "school_email_verified_at")
    private LocalDateTime schoolEmailVerifiedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /** 이용 제한(정지) 종료 시각. 이 시각 전까지 로그인·API 이용 불가. 탈퇴·재가입해도 유지한다. */
    @Column(name = "suspended_until")
    private LocalDateTime suspendedUntil;

    /** 온보딩 완료 시각. 교직원·외부인은 학번이 없어 이 값으로만 온보딩 완료를 판단한다. */
    @Column(name = "onboarded_at")
    private LocalDateTime onboardedAt;

    /** 교직원 승인 시각. 승인 전(null)인 교직원은 외부인과 같은 권한이다. */
    @Column(name = "staff_approved_at")
    private LocalDateTime staffApprovedAt;

    /** 교직원이 직접 적은 담당 학과. 관리자가 승인할 때 식별하는 용도이며 권한이나 졸업 판정에는 쓰지 않는다. */
    @Column(name = "staff_department", length = STAFF_DEPARTMENT_MAX_LENGTH)
    private String staffDepartment;

    public static final int STAFF_DEPARTMENT_MAX_LENGTH = 100;

    /** 탈퇴 1년이 지나 파기한 카카오 회원번호 자리에 넣는 값의 접두사. 뒤에 회원 ID를 붙여 unique를 지킨다. */
    public static final String WITHDRAWN_OAUTH_ID_PREFIX = "withdrawn:";

    public static Member registerSocialMember(SocialIdentity identity) {
        Member member = new Member();
        member.role = Role.STUDENT;
        member.mirrorKakao(identity);
        return member;
    }

    // 구 버전 호환용 카카오 값. 새 제공자의 식별값은 이 필드에 넣지 않는다.
    public void mirrorKakao(SocialIdentity identity) {
        if (identity.provider() == com.donggree.user.internal.domain.enums.SocialProvider.KAKAO) {
            oauthId = identity.subject();
            email = identity.email() != null && identity.email().length() <= 50 ? identity.email() : null;
        }
    }

    public void forgetKakao() {
        oauthId = null;
        email = null;
    }

    private Member(String oauthId, String email) {
        this.oauthId = requireText(oauthId, "oauthId", 255);
        this.email = requireText(email, "email", 50);
        this.role = Role.STUDENT;
        this.identityVerified = false;
    }

    public static Member registerKakaoMember(String oauthId, String email) {
        return new Member(oauthId, email);
    }

    /**
     * 온보딩을 완료하고 회원 유형·학번·이름을 설정한다. 닉네임은 이름과 동일한 값으로 초기화한다.
     * 동국대 학생만 학번을 저장하고, 교직원·외부인은 보낸 학번을 무시한다. 교직원은 승인 대기로 시작한다.
     * SUPER_ADMIN은 역할을 유지하고 학생으로만 온보딩한다.
     *
     * @throws IllegalStateException    이미 온보딩을 마쳤거나 SUPER_ADMIN이 학생 외 유형을 고른 경우
     * @throws IllegalArgumentException 학번(학생)·이름이 비었거나 길이를 넘는 경우
     */
    public void completeOnboarding(MemberType type, String studentId, String name, LocalDateTime now) {
        if (hasCompletedOnboarding()) {
            throw new IllegalStateException("이미 온보딩이 완료된 회원입니다.");
        }
        java.util.Objects.requireNonNull(type, "type");
        if (role == Role.SUPER_ADMIN && type != MemberType.STUDENT) {
            throw new IllegalStateException("관리자는 학생으로만 온보딩할 수 있습니다.");
        }
        Role nextRole = role == Role.SUPER_ADMIN ? Role.SUPER_ADMIN : type.toRole();
        String validatedStudentId = nextRole.isDonggukStudent() ? requireText(studentId, "studentId", 10) : null;
        String validatedName = requireText(name, "name", 5);
        this.role = nextRole;
        this.studentId = validatedStudentId;
        this.name = validatedName;
        this.nickname = this.name;
        this.staffApprovedAt = null;
        this.onboardedAt = java.util.Objects.requireNonNull(now);
    }

    public boolean hasCompletedOnboarding() {
        return onboardedAt != null;
    }

    /**
     * 요청 유형으로 바꾸는지 판단한다. null이거나 지금과 같은 유형(SUPER_ADMIN은 학생)이면 바꾸지 않는다.
     */
    public boolean isMemberTypeChange(MemberType requested) {
        if (requested == null) {
            return false;
        }
        Role current = role == Role.SUPER_ADMIN ? Role.STUDENT : role;
        return current != requested.toRole();
    }

    /** 외부인만 학생 또는 교직원(승인 대기)으로 유형을 바꿀 수 있다. 학생·교직원은 그 유형으로 고정이다. */
    public boolean canChangeMemberTypeTo(MemberType requested) {
        return !isMemberTypeChange(requested) || (role == Role.EXTERNAL && requested != MemberType.EXTERNAL);
    }

    /**
     * 프로필 정보와 회원 유형을 수정한다. 유형이 바뀌면 바뀐 유형 기준으로 학번을 다룬다.
     * 동국대 학생(SUPER_ADMIN 포함)은 학번이 필수이고, 교직원·외부인은 학번을 저장하지 않는다.
     *
     * @param requestedType 바꿀 유형. null이면 유지
     * @throws IllegalStateException    온보딩 미완료, 허용되지 않는 유형 변경, 본인 인증 후 학번·이름 변경 시
     * @throws IllegalArgumentException 학번(학생)·이름·닉네임이 비었거나 길이를 넘는 경우
     */
    public void updateProfile(MemberType requestedType, String studentId, String name, String nickname) {
        if (!hasCompletedOnboarding()) {
            throw new IllegalStateException("온보딩을 먼저 완료해야 합니다.");
        }
        if (!canChangeMemberTypeTo(requestedType)) {
            throw new IllegalStateException("회원 유형을 변경할 수 없습니다.");
        }
        Role nextRole = isMemberTypeChange(requestedType) ? requestedType.toRole() : role;
        String validatedStudentId = nextRole.isDonggukStudent() ? requireText(studentId, "studentId", 10) : null;
        String validatedName = requireText(name, "name", 5);
        String validatedNickname = requireText(nickname, "nickname", 8);

        if (identityVerified
                && (!java.util.Objects.equals(this.studentId, validatedStudentId)
                        || !java.util.Objects.equals(this.name, validatedName))) {
            throw new IllegalStateException("본인 인증 완료 후에는 학번과 이름을 변경할 수 없습니다.");
        }

        if (nextRole != role) {
            this.role = nextRole;
            this.staffApprovedAt = null;
        }
        this.studentId = validatedStudentId;
        this.name = validatedName;
        this.nickname = validatedNickname;
    }

    /**
     * 교직원의 담당 학과를 저장한다. 비어 있으면 값이 없는 것으로 저장한다.
     *
     * @throws IllegalStateException    교직원이 아닌 경우
     * @throws IllegalArgumentException 앞뒤 공백을 뺀 길이가 100자를 넘는 경우
     */
    public void assignStaffDepartment(String department) {
        if (role != Role.STAFF) {
            throw new IllegalStateException("교직원만 담당 학과를 저장할 수 있습니다.");
        }
        this.staffDepartment = department == null || department.isBlank()
                ? null
                : requireText(department, "staffDepartment", STAFF_DEPARTMENT_MAX_LENGTH);
    }

    /** 승인 대기 중인 교직원을 승인한다. 교직원이 아니거나 이미 승인했으면 {@link IllegalStateException}. */
    public void approveStaff(LocalDateTime approvedAt) {
        if (!isStaffApprovalPending()) {
            throw new IllegalStateException("승인 대기 중인 교직원이 아닙니다.");
        }
        this.staffApprovedAt = java.util.Objects.requireNonNull(approvedAt);
    }

    /** 온보딩을 마친 동국대 학생(SUPER_ADMIN 포함)인지. 학생 전용 기능의 허용 기준이다. */
    public boolean isDonggukStudent() {
        return hasCompletedOnboarding() && role.isDonggukStudent();
    }

    /** 관리자 승인을 받은 교직원인지. 교직원 배지·동글맵 쓰기 기준이다. */
    public boolean isApprovedStaff() {
        return role == Role.STAFF && staffApprovedAt != null;
    }

    public boolean isStaffApprovalPending() {
        return role == Role.STAFF && staffApprovedAt == null;
    }

    /**
     * 본인 인증을 완료 처리한다. PDF 업로드 트랜잭션에서 회원 공개 서비스를 통해 동기 호출된다.
     */
    public void verifyIdentity() {
        this.identityVerified = true;
    }

    public boolean isSchoolEmailVerified() {
        return schoolEmailVerifiedAt != null;
    }

    /** PDF 본인인증 또는 학교 이메일 인증 중 하나라도 완료했으면 인증된 학생으로 본다. */
    public boolean isStudentVerified() {
        return identityVerified || isSchoolEmailVerified();
    }

    public void verifySchoolEmail(SchoolEmailAddress address, LocalDateTime verifiedAt) {
        this.schoolEmail = address.value();
        this.schoolEmailVerifiedAt = java.util.Objects.requireNonNull(verifiedAt);
    }

    public void updateRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    public void clearRefreshToken() {
        this.refreshToken = null;
    }

    /**
     * 회원 탈퇴를 처리한다.
     * deletedAt을 현재 시각으로 기록하고, 이름·닉네임·이메일·프로필·학번·학교 이메일·본인 인증을 즉시 비운다.
     * 카카오 회원번호와 정지 종료 시각은 재가입을 통한 정지 회피를 막기 위해 남긴다(1년 뒤 회원번호 파기).
     * 회원 유형·온보딩·교직원 승인·담당 학과도 초기화한다. 관리자 지정(SUPER_ADMIN)은 회원 유형이 아니므로 유지한다.
     * 이미 탈퇴한 회원이면 {@link IllegalStateException}을 던진다.
     */
    public void withdraw() {
        if (isDeleted()) {
            throw new IllegalStateException("이미 탈퇴한 회원입니다.");
        }
        this.deletedAt = LocalDateTime.now();
        this.refreshToken = null;
        this.studentId = null;
        this.name = null;
        this.nickname = null;
        this.email = null;
        this.profileUrl = null;
        this.identityVerified = false;
        this.schoolEmail = null;
        this.schoolEmailVerifiedAt = null;
        resetMemberType();
    }

    /**
     * 탈퇴한 회원을 재활성화한다.
     * deletedAt을 해제하고 프로필 정보를 초기 상태로 복원하여 온보딩부터 다시 시작하도록 한다.
     * 탈퇴 때 비운 이메일은 카카오에서 다시 받은 값으로 채운다.
     * 활성 상태의 회원에게 호출하면 {@link IllegalStateException}을 던진다.
     */
    public void reactivate(String email) {
        if (!isDeleted()) {
            throw new IllegalStateException("탈퇴하지 않은 회원은 재활성화할 수 없습니다.");
        }
        this.email = requireText(email, "email", 50);
        this.deletedAt = null;
        this.studentId = null;
        this.name = null;
        this.nickname = null;
        this.profileUrl = null;
        this.identityVerified = false;
        this.schoolEmail = null;
        this.schoolEmailVerifiedAt = null;
        resetMemberType();
    }

    private void resetMemberType() {
        if (role != Role.SUPER_ADMIN) {
            this.role = Role.STUDENT;
        }
        this.onboardedAt = null;
        this.staffApprovedAt = null;
        this.staffDepartment = null;
    }

    /** 지금 정지 중인지. 종료 시각이 지나면 별도 처리 없이 다시 이용할 수 있다. */
    public boolean isSuspended(LocalDateTime now) {
        return suspendedUntil != null && suspendedUntil.isAfter(now);
    }

    /** 정지 종료 시각을 정한다. 이전 정지보다 짧아도 새 값으로 바꾸고, 기존 로그인 토큰은 끊는다. */
    public void suspendUntil(LocalDateTime until) {
        this.suspendedUntil = java.util.Objects.requireNonNull(until);
        this.refreshToken = null;
    }

    public void liftSuspension() {
        this.suspendedUntil = null;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    private static String requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }

        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " must be " + maxLength + " characters or less");
        }

        return trimmed;
    }
}
