package com.donggree.place.internal.application;

import com.donggree.place.internal.domain.PlaceBookmarkRepository;
import com.donggree.place.internal.domain.PlaceEditHistoryRepository;
import com.donggree.place.internal.domain.PlaceReportRepository;
import com.donggree.place.internal.domain.PlaceRepository;
import com.donggree.place.internal.domain.PlaceReviewRepository;
import com.donggree.place.internal.domain.ReviewReportRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 회원 탈퇴 시 장소·수정 이력·신고·리뷰는 남기고 등록자·수정자·신고자·리뷰 작성자 연결만 끊는다.
 * 화면에는 "탈퇴한 회원"으로 보인다. 본인만 보던 북마크는 지운다.
 *
 * <p>탈퇴 회원이 같은 카카오 계정으로 다시 로그인하면 같은 회원 ID가 재활성화되므로,
 * ID를 남기면 재가입자가 이전 기여의 작성자로 다시 연결된다. 재처리되어도 결과가 같다(멱등).
 */
@Component
@RequiredArgsConstructor
public class PlaceMemberWithdrawnEventListener {

    private final PlaceRepository placeRepository;
    private final PlaceEditHistoryRepository editHistoryRepository;
    private final PlaceReportRepository reportRepository;
    private final PlaceReviewRepository reviewRepository;
    private final ReviewReportRepository reviewReportRepository;
    private final PlaceBookmarkRepository bookmarkRepository;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        placeRepository.clearCreatedBy(event.memberId());
        editHistoryRepository.clearEditor(event.memberId());
        reportRepository.clearReporter(event.memberId());
        reviewRepository.clearAuthor(event.memberId());
        reviewReportRepository.clearReporter(event.memberId());
        bookmarkRepository.deleteByMember(event.memberId());
    }
}
