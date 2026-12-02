package com.donggree.user.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.UserIdentityService;
import com.donggree.user.internal.application.exception.UserErrorCode;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import lombok.RequiredArgsConstructor;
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
    }

    @Override
    @Transactional
    public void verifyIdentityIfMatch(Long memberId, String pdfStudentId, String pdfName) {
        if (pdfStudentId == null || pdfName == null) {
            return;
        }
        memberRepository.findById(memberId).ifPresent(member -> {
            if (member.isDonggukStudent()
                    && member.getStudentId() != null
                    && pdfStudentId.equals(member.getStudentId())
                    && pdfName.equals(member.getName())) {
                member.verifyIdentity();
            }
        });
    }
}
