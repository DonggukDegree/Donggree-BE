package com.donggree.user.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.UserIdentityService;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserIdentityServiceImpl implements UserIdentityService {

    private final MemberRepository memberRepository;

    @Override
    @Transactional(readOnly = true)
    public void validatePdfOwner(Long memberId, String pdfStudentId, String pdfName) {
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(UserErrorCode.MEMBER_NOT_FOUND));

        // 교직원·외부인·온보딩 전 회원은 학번이 없어 본인 확인을 할 수 없으므로 업로드 자체를 막는다.
        if (!member.isDonggukStudent() || member.getStudentId() == null) {
            throw new GeneralException(UserErrorCode.DONGGUK_STUDENT_ONLY);
        }
        if (!pdfStudentId.equals(member.getStudentId()) || !pdfName.equals(member.getName())) {
            throw new GeneralException(UserErrorCode.PDF_OWNER_MISMATCH);
        }
        requireNotVerifiedByOther(member);
    }

    @Override
    @Transactional
    public void verifyIdentityIfMatch(Long memberId, String pdfStudentId, String pdfName) {
        if (pdfStudentId == null || pdfName == null) {
            return;
        }
        // 인증과 동시에 학번이나 이름을 바꿔 다른 사람의 학번으로 인증되는 일을 막으려고 회원 행을 잠근다.
        memberRepository.findByIdForUpdate(memberId).ifPresent(member -> {
            if (member.isDonggukStudent()
                    && member.getStudentId() != null
                    && pdfStudentId.equals(member.getStudentId())
                    && pdfName.equals(member.getName())) {
                if (member.isIdentityVerified()) return;
                requireNotVerifiedByOther(member);
                member.verifyIdentity();
                try {
                    memberRepository.flush();
                } catch (DataIntegrityViolationException exception) {
                    // 같은 학번의 두 회원이 동시에 인증하면 DB의 부분 유니크 인덱스가 최종 차단한다.
                    throw new GeneralException(UserErrorCode.DUPLICATE_STUDENT_ID, exception, "identity_verification");
                }
            }
        });
    }

    private void requireNotVerifiedByOther(Member member) {
        if (!member.isIdentityVerified()
                && memberRepository.existsByStudentIdAndIdentityVerifiedTrueAndIdNot(
                        member.getStudentId(), member.getId())) {
            throw new GeneralException(UserErrorCode.DUPLICATE_STUDENT_ID);
        }
    }
}
