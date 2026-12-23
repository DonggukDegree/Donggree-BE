package com.donggree.user.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.user.ProfileCharacter;
import com.donggree.user.internal.domain.enums.MemberType;
import com.donggree.user.internal.domain.enums.Role;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class MemberTest {

    @Test
    void 카카오_회원_등록_시_기본_권한과_온보딩_미완료_상태로_초기화한다() {
        Member member = createMember();

        assertThat(member.getStudentId()).isNull();
        assertThat(member.getName()).isNull();
        assertThat(member.getNickname()).isNull();
        assertThat(member.getEmail()).isEqualTo("alice@example.com");
        assertThat(member.getOauthId()).isEqualTo("kakao-123");
        assertThat(member.getProfileUrl()).isNull();
        assertThat(member.getRole()).isEqualTo(Role.STUDENT);
        assertThat(member.hasCompletedOnboarding()).isFalse();
    }

    @Test
    void 카카오_회원_등록_시_문자열_앞뒤_공백을_제거한다() {
        Member member = Member.registerKakaoMember(" kakao-123 ", " alice@example.com ");

        assertThat(member.getOauthId()).isEqualTo("kakao-123");
        assertThat(member.getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    void 온보딩_완료_시_학번과_이름을_저장하고_닉네임을_이름으로_초기화한다() {
        Member member = createMember();

        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());

        assertThat(member.getStudentId()).isEqualTo("2023123456");
        assertThat(member.getName()).isEqualTo("하승연");
        assertThat(member.getNickname()).isEqualTo("하승연");
        assertThat(member.hasCompletedOnboarding()).isTrue();
    }

    @Test
    void 온보딩_완료_시_문자열_앞뒤_공백을_제거한다() {
        Member member = createMember();

        member.completeOnboarding(MemberType.STUDENT, " 2023123456 ", " 하승연 ", LocalDateTime.now());

        assertThat(member.getStudentId()).isEqualTo("2023123456");
        assertThat(member.getName()).isEqualTo("하승연");
    }

    @Test
    void 이미_온보딩_완료된_상태에서_재호출하면_예외가_발생한다() {
        Member member = createMember();
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());

        assertThatThrownBy(
                        () -> member.completeOnboarding(MemberType.STUDENT, "2023999999", "홍길동", LocalDateTime.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 카카오_회원_등록_시_필수값이_비어있으면_예외가_발생한다() {
        assertThatThrownBy(() -> Member.registerKakaoMember("", "alice@example.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 온보딩_완료_시_학번이_비어있거나_길이_제한을_넘으면_예외가_발생한다() {
        Member member = createMember();

        assertThatThrownBy(() -> member.completeOnboarding(MemberType.STUDENT, "", "하승연", LocalDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(
                        () -> member.completeOnboarding(MemberType.STUDENT, "20231234567", "하승연", LocalDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 온보딩_완료_시_이름이_비어있거나_길이_제한을_넘으면_예외가_발생한다() {
        Member member = createMember();

        assertThatThrownBy(() -> member.completeOnboarding(MemberType.STUDENT, "2023123456", "", LocalDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() ->
                        member.completeOnboarding(MemberType.STUDENT, "2023123456", "여섯글자이름임", LocalDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 리프레시_토큰을_저장한다() {
        Member member = createMember();

        member.updateRefreshToken("refresh-token-value");

        assertThat(member.getRefreshToken()).isEqualTo("refresh-token-value");
    }

    @Test
    void 리프레시_토큰을_삭제하면_null이_된다() {
        Member member = createMember();
        member.updateRefreshToken("refresh-token-value");

        member.clearRefreshToken();

        assertThat(member.getRefreshToken()).isNull();
    }

    // --- withdraw 테스트 ---

    @Test
    void 탈퇴하면_deletedAt이_기록되고_refreshToken과_studentId가_초기화된다() {
        Member member = createMember();
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        member.updateRefreshToken("refresh-token-value");

        member.withdraw();

        assertThat(member.getDeletedAt()).isNotNull();
        assertThat(member.getRefreshToken()).isNull();
        assertThat(member.getStudentId()).isNull();
        assertThat(member.isDeleted()).isTrue();
    }

    @Test
    void 탈퇴하면_이름_닉네임_이메일_본인인증을_즉시_비우고_카카오_회원번호는_남긴다() {
        Member member = createMember();
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        member.verifyIdentity();
        String oauthId = member.getOauthId();

        member.withdraw();

        assertThat(member.getName()).isNull();
        assertThat(member.getNickname()).isNull();
        assertThat(member.getEmail()).isNull();
        assertThat(member.getProfileUrl()).isNull();
        assertThat(member.isIdentityVerified()).isFalse();
        assertThat(member.getOauthId()).isEqualTo(oauthId);
    }

    @Test
    void 이미_탈퇴한_회원이_다시_탈퇴하면_예외가_발생한다() {
        Member member = createMember();
        member.withdraw();

        assertThatThrownBy(member::withdraw).isInstanceOf(IllegalStateException.class);
    }

    // --- reactivate 테스트 ---

    @Test
    void 재활성화하면_deletedAt이_해제되고_프로필이_초기_상태로_복원된다() {
        Member member = createMember();
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        member.verifyIdentity();
        member.withdraw();

        member.reactivate("again@kakao.com");

        assertThat(member.getEmail()).isEqualTo("again@kakao.com");
        assertThat(member.getDeletedAt()).isNull();
        assertThat(member.isDeleted()).isFalse();
        assertThat(member.getStudentId()).isNull();
        assertThat(member.getName()).isNull();
        assertThat(member.getNickname()).isNull();
        assertThat(member.getProfileUrl()).isNull();
        assertThat(member.isIdentityVerified()).isFalse();
    }

    @Test
    void 재활성화_후_온보딩을_다시_진행할_수_있다() {
        Member member = createMember();
        member.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        member.withdraw();
        member.reactivate("again@kakao.com");

        assertThat(member.hasCompletedOnboarding()).isFalse();

        member.completeOnboarding(MemberType.STUDENT, "2023999999", "홍길동", LocalDateTime.now());

        assertThat(member.getStudentId()).isEqualTo("2023999999");
        assertThat(member.getName()).isEqualTo("홍길동");
        assertThat(member.hasCompletedOnboarding()).isTrue();
    }

    @Test
    void 활성_상태의_회원을_재활성화하면_예외가_발생한다() {
        Member member = createMember();

        assertThatThrownBy(() -> member.reactivate("again@kakao.com")).isInstanceOf(IllegalStateException.class);
    }

    // --- 회원 유형 ---

    @Test
    void 교직원_외부인_온보딩은_학번을_저장하지_않고_온보딩_시각으로_완료를_판단한다() {
        Member staff = createMember();
        staff.completeOnboarding(MemberType.STAFF, "2023123456", "김교수", LocalDateTime.now());
        Member external = createMember();
        external.completeOnboarding(MemberType.EXTERNAL, null, "방문자", LocalDateTime.now());

        assertThat(staff.getRole()).isEqualTo(Role.STAFF);
        assertThat(staff.getStudentId()).isNull();
        assertThat(staff.hasCompletedOnboarding()).isTrue();
        assertThat(staff.isStaffApprovalPending()).isTrue();
        assertThat(staff.isApprovedStaff()).isFalse();
        assertThat(staff.isDonggukStudent()).isFalse();
        assertThat(external.getRole()).isEqualTo(Role.EXTERNAL);
        assertThat(external.getStudentId()).isNull();
        assertThat(external.hasCompletedOnboarding()).isTrue();
        assertThat(external.isDonggukStudent()).isFalse();
    }

    @Test
    void 온보딩_전에는_기본_역할이_학생이어도_동국대_학생_기능을_쓸_수_없다() {
        assertThat(createMember().isDonggukStudent()).isFalse();
    }

    @Test
    void 관리자는_역할을_유지한_채_학생으로만_온보딩한다() {
        Member admin = createMember();
        org.springframework.test.util.ReflectionTestUtils.setField(admin, "role", Role.SUPER_ADMIN);

        assertThatThrownBy(() -> admin.completeOnboarding(MemberType.STAFF, null, "관리자", LocalDateTime.now()))
                .isInstanceOf(IllegalStateException.class);
        admin.completeOnboarding(MemberType.STUDENT, "2023123456", "관리자", LocalDateTime.now());

        assertThat(admin.getRole()).isEqualTo(Role.SUPER_ADMIN);
        assertThat(admin.isDonggukStudent()).isTrue();
        assertThat(admin.isMemberTypeChange(MemberType.STUDENT)).isFalse();
        assertThat(admin.canChangeMemberTypeTo(MemberType.EXTERNAL)).isFalse();
    }

    @Test
    void 외부인만_학생이나_교직원으로_유형을_바꿀_수_있다() {
        Member external = createMember();
        external.completeOnboarding(MemberType.EXTERNAL, null, "방문자", LocalDateTime.now());
        Member student = createMember();
        student.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        Member staff = createMember();
        staff.completeOnboarding(MemberType.STAFF, null, "김교수", LocalDateTime.now());

        assertThat(external.canChangeMemberTypeTo(MemberType.STUDENT)).isTrue();
        assertThat(external.canChangeMemberTypeTo(MemberType.STAFF)).isTrue();
        assertThat(student.canChangeMemberTypeTo(MemberType.STAFF)).isFalse();
        assertThat(student.canChangeMemberTypeTo(MemberType.STUDENT)).isTrue();
        assertThat(staff.canChangeMemberTypeTo(MemberType.EXTERNAL)).isFalse();
        assertThat(staff.canChangeMemberTypeTo(null)).isTrue();
        assertThatThrownBy(() -> student.updateProfile(MemberType.EXTERNAL, null, "하승연", "동동이"))
                .isInstanceOf(IllegalStateException.class);

        external.updateProfile(MemberType.STAFF, "2023123456", "방문자", "교직원");

        assertThat(external.getRole()).isEqualTo(Role.STAFF);
        assertThat(external.getStudentId()).isNull();
        assertThat(external.isStaffApprovalPending()).isTrue();
    }

    @Test
    void 교직원은_학번_없이_프로필을_수정한다() {
        Member staff = createMember();
        staff.completeOnboarding(MemberType.STAFF, null, "김교수", LocalDateTime.now());

        staff.updateProfile(null, null, "김교수", "교수님");

        assertThat(staff.getStudentId()).isNull();
        assertThat(staff.getNickname()).isEqualTo("교수님");
    }

    @Test
    void 담당_학과는_교직원만_100자까지_저장하고_비어_있으면_없는_값으로_둔다() {
        Member staff = createMember();
        staff.completeOnboarding(MemberType.STAFF, null, "김교수", LocalDateTime.now());
        Member student = createMember();
        student.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());

        staff.assignStaffDepartment(" " + "가".repeat(100) + " ");
        assertThat(staff.getStaffDepartment()).isEqualTo("가".repeat(100));
        assertThatThrownBy(() -> staff.assignStaffDepartment("가".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class);
        staff.assignStaffDepartment("  ");
        assertThat(staff.getStaffDepartment()).isNull();
        assertThatThrownBy(() -> student.assignStaffDepartment("법학과")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 승인_대기_교직원만_승인할_수_있다() {
        Member staff = createMember();
        staff.completeOnboarding(MemberType.STAFF, null, "김교수", LocalDateTime.now());
        Member student = createMember();
        student.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());

        staff.approveStaff(LocalDateTime.now());

        assertThat(staff.isApprovedStaff()).isTrue();
        assertThat(staff.isStaffApprovalPending()).isFalse();
        assertThatThrownBy(() -> staff.approveStaff(LocalDateTime.now())).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> student.approveStaff(LocalDateTime.now())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 탈퇴하면_회원_유형_온보딩_교직원_승인이_초기화되고_관리자_지정은_유지된다() {
        Member staff = createMember();
        staff.completeOnboarding(MemberType.STAFF, null, "김교수", LocalDateTime.now());
        staff.assignStaffDepartment("법학과");
        staff.approveStaff(LocalDateTime.now());
        Member admin = createMember();
        org.springframework.test.util.ReflectionTestUtils.setField(admin, "role", Role.SUPER_ADMIN);
        admin.completeOnboarding(MemberType.STUDENT, "2023123456", "관리자", LocalDateTime.now());

        staff.withdraw();
        admin.withdraw();

        assertThat(staff.getRole()).isEqualTo(Role.STUDENT);
        assertThat(staff.hasCompletedOnboarding()).isFalse();
        assertThat(staff.getStaffApprovedAt()).isNull();
        assertThat(staff.getStaffDepartment()).isNull();
        assertThat(admin.getRole()).isEqualTo(Role.SUPER_ADMIN);
        assertThat(admin.hasCompletedOnboarding()).isFalse();
    }

    private Member createMember() {
        return Member.registerKakaoMember("kakao-123", "alice@example.com");
    }

    @Test
    void 프로필_캐릭터는_학생만_고르고_탈퇴하면_지운다() {
        Member student = Member.registerKakaoMember("kakao-1", "a@example.com");
        assertThatThrownBy(() -> student.chooseProfileCharacter(ProfileCharacter.PARTY))
                .isInstanceOf(IllegalStateException.class);
        student.completeOnboarding(MemberType.STUDENT, "2023123456", "하승연", LocalDateTime.now());
        student.chooseProfileCharacter(ProfileCharacter.PARTY);
        assertThat(student.getProfileCharacter()).isEqualTo(ProfileCharacter.PARTY);
        student.withdraw();
        assertThat(student.getProfileCharacter()).isNull();

        Member staff = Member.registerKakaoMember("kakao-2", "b@example.com");
        staff.completeOnboarding(MemberType.STAFF, null, "김교수", LocalDateTime.now());
        assertThatThrownBy(() -> staff.chooseProfileCharacter(ProfileCharacter.PARTY))
                .isInstanceOf(IllegalStateException.class);
    }
}
