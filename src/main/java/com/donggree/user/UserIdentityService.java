package com.donggree.user;

/**
 * PDF 업로드 시 회원 본인 확인을 위한 공개 인터페이스.
 * transcript 모듈에서 호출한다.
 */
public interface UserIdentityService {

    /**
     * PDF에서 파싱한 학번·이름이 회원 정보와 일치하는지 검증한다.
     * 온보딩을 마친 동국대 학생(SUPER_ADMIN 포함)이 아니면 403(USER403_2), 불일치면 403(USER403_1),
     * 다른 회원이 이미 본인 인증한 학번이면 409(USER409_2)
     * {@link com.donggree.global.apiPayload.exception.GeneralException}을 던진다.
     *
     * @param memberId     업로드 요청 회원 ID
     * @param pdfStudentId PDF에서 파싱한 학번
     * @param pdfName      PDF에서 파싱한 성명
     */
    void validatePdfOwner(Long memberId, String pdfStudentId, String pdfName);

    /**
     * PDF 학번·이름이 회원 정보와 일치하면 본인 인증 완료 처리한다.
     * 동국대 학생이 아니거나 불일치이면 아무 작업도 하지 않는다. 다른 회원이 이미 인증한 학번이면 409(USER409_2)를 던진다.
     *
     * @param memberId     업로드 요청 회원 ID
     * @param pdfStudentId PDF에서 파싱한 학번
     * @param pdfName      PDF에서 파싱한 성명
     */
    void verifyIdentityIfMatch(Long memberId, String pdfStudentId, String pdfName);
}
