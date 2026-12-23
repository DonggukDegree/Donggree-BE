package com.donggree.user.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.MemberProfile;
import com.donggree.user.UserLookupService;
import com.donggree.user.WriteAccess;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.enums.Role;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserLookupServiceImpl implements UserLookupService {

    private final MemberRepository memberRepository;

    @Override
    @Transactional(readOnly = true)
    public WriteAccess findWriteAccess(Long memberId) {
        return memberRepository
                .findById(memberId)
                .map(UserLookupServiceImpl::writeAccess)
                .orElse(WriteAccess.READ_ONLY);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isStudentVerified(Long memberId) {
        return memberRepository
                .findById(memberId)
                .map(member -> member.isDonggukStudent() && member.isStudentVerified())
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isDonggukStudent(Long memberId) {
        return memberRepository.findById(memberId).map(Member::isDonggukStudent).orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireDonggukStudent(Long memberId) {
        if (!isDonggukStudent(memberId)) {
            throw new GeneralException(UserErrorCode.DONGGUK_STUDENT_ONLY);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Integer> findAdmissionYear(Long memberId) {
        return memberRepository
                .findById(memberId)
                .map(Member::getStudentId)
                .filter(studentId -> studentId.matches("\\d{10}"))
                .map(studentId -> Integer.valueOf(studentId.substring(0, 4)));
    }

    /** 탈퇴 회원은 엔티티의 삭제 제외 조건으로 조회되지 않아 결과에서 빠진다. */
    @Override
    @Transactional(readOnly = true)
    public Map<Long, MemberProfile> findProfiles(Collection<Long> memberIds) {
        var ids = memberIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return memberRepository.findAllById(ids).stream()
                .map(member -> new MemberProfile(
                        member.getId(),
                        member.getNickname(),
                        member.getProfileUrl(),
                        member.isApprovedStaff(),
                        member.getProfileCharacter()))
                .collect(Collectors.toMap(MemberProfile::memberId, Function.identity()));
    }

    /** 학생(SUPER_ADMIN 포함)은 학생 인증, 교직원은 관리자 승인이 있어야 쓴다. 외부인은 읽기만 한다. */
    private static WriteAccess writeAccess(Member member) {
        if (member.getRole().isDonggukStudent()) {
            return member.isStudentVerified() ? WriteAccess.ALLOWED : WriteAccess.STUDENT_VERIFICATION_REQUIRED;
        }
        if (member.getRole() == Role.STAFF) {
            return member.isApprovedStaff() ? WriteAccess.ALLOWED : WriteAccess.STAFF_APPROVAL_PENDING;
        }
        return WriteAccess.READ_ONLY;
    }
}
