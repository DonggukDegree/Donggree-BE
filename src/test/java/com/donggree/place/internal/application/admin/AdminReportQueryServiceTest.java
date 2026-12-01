package com.donggree.place.internal.application.admin;

import static com.donggree.place.internal.domain.PlaceFixtures.NEAR_CAMPUS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.place.internal.application.PlaceQueries;
import com.donggree.place.internal.application.exception.PlaceErrorCode;
import com.donggree.place.internal.application.readmodel.RatingSummary;
import com.donggree.place.internal.domain.Place;
import com.donggree.place.internal.domain.PlaceEditHistory;
import com.donggree.place.internal.domain.PlaceEditHistoryRepository;
import com.donggree.place.internal.domain.PlaceFixtures;
import com.donggree.place.internal.domain.PlaceInfo;
import com.donggree.place.internal.domain.PlaceReport;
import com.donggree.place.internal.domain.PlaceReportRepository;
import com.donggree.place.internal.domain.PlaceRepository;
import com.donggree.place.internal.domain.PlaceReviewRepository;
import com.donggree.place.internal.domain.ReviewReportRepository;
import com.donggree.place.internal.domain.enums.PlaceReportReason;
import com.donggree.place.internal.domain.enums.PlaceReportStatus;
import com.donggree.place.internal.domain.enums.PlaceReviewStatus;
import com.donggree.place.internal.domain.enums.PlaceStatus;
import com.donggree.place.internal.domain.enums.PlaceTag;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AdminReportQueryServiceTest {

    private static final AdminMemberSummary REGISTRANT =
            new AdminMemberSummary(1L, "등록자", "김등록", "2026000001", "AI융합대학", "컴퓨터공학전공", null);
    private static final AdminMemberSummary EDITOR =
            new AdminMemberSummary(7L, "수정자", "이수정", "2026000007", "경영대학", "경영학과", null);

    private final PlaceReportRepository placeReportRepository = mock(PlaceReportRepository.class);
    private final ReviewReportRepository reviewReportRepository = mock(ReviewReportRepository.class);
    private final PlaceRepository placeRepository = mock(PlaceRepository.class);
    private final PlaceReviewRepository reviewRepository = mock(PlaceReviewRepository.class);
    private final PlaceEditHistoryRepository editHistoryRepository = mock(PlaceEditHistoryRepository.class);
    private final AdminMemberReader memberReader = mock(AdminMemberReader.class);
    private final PlaceQueries placeQueries = mock(PlaceQueries.class);
    private final AdminReportQueryService service = new AdminReportQueryService(
            placeReportRepository,
            reviewReportRepository,
            placeRepository,
            reviewRepository,
            editHistoryRepository,
            memberReader,
            placeQueries);

    @Test
    void 숨긴_장소도_상세에_좌표_등록자_리뷰_신고_집계와_수정_이력_신고_전체를_최신순으로_담는다() {
        Place place = PlaceFixtures.place(10L, "동국반점", NEAR_CAMPUS);
        PlaceEditHistory history = place.editInfo(
                        7L, new PlaceInfo("광고 문구", null, List.of(), List.of(PlaceTag.GENUINE)))
                .orElseThrow();
        ReflectionTestUtils.setField(history, "id", 5L);
        place.hide();
        PlaceReport older = report(1L, 10L, 9L);
        older.resolve(java.time.LocalDateTime.now());
        PlaceReport newer = report(2L, 10L, 8L);
        given(placeRepository.findById(10L)).willReturn(Optional.of(place));
        given(placeRepository.findAllById(List.of(10L))).willReturn(List.of(place));
        given(placeReportRepository.findByPlaceIdOrderByIdAsc(10L)).willReturn(List.of(older, newer));
        given(placeReportRepository.countByPlaceIdAndStatus(10L, PlaceReportStatus.PENDING))
                .willReturn(1L);
        given(editHistoryRepository.findTop20ByPlaceIdOrderByIdDesc(10L)).willReturn(List.of(history));
        given(memberReader.read(anyCollection())).willReturn(Map.of(1L, REGISTRANT, 7L, EDITOR));
        given(reviewRepository.countByPlaceIdAndDeletedAtIsNull(10L)).willReturn(3L);
        given(reviewRepository.countByPlaceIdAndStatusAndDeletedAtIsNull(10L, PlaceReviewStatus.HIDDEN))
                .willReturn(1L);
        given(placeQueries.findRatingSummary(10L)).willReturn(RatingSummary.of(4.25, 2));

        var detail = service.getPlace(10L);

        assertThat(detail.place().id()).isEqualTo(10L);
        assertThat(detail.place().status()).isEqualTo(PlaceStatus.HIDDEN);
        assertThat(detail.place().businessHours()).isEqualTo("광고 문구");
        assertThat(detail.latitude()).isEqualTo(NEAR_CAMPUS.latitude());
        assertThat(detail.longitude()).isEqualTo(NEAR_CAMPUS.longitude());
        assertThat(detail.registrant()).isEqualTo(REGISTRANT);
        assertThat(detail.reviewCount()).isEqualTo(3);
        assertThat(detail.hiddenReviewCount()).isEqualTo(1);
        assertThat(detail.averageRating()).isEqualTo(4.3);
        assertThat(detail.pendingReportCount()).isEqualTo(1);
        assertThat(detail.totalReportCount()).isEqualTo(2);
        assertThat(detail.editHistories()).singleElement().satisfies(item -> {
            assertThat(item.historyId()).isEqualTo(5L);
            assertThat(item.editor()).isEqualTo(EDITOR);
            assertThat(item.before().businessHours()).isEqualTo("평일 11:00-21:00");
            assertThat(item.after().tags()).containsExactly(PlaceTag.GENUINE);
        });
        assertThat(detail.placeReports())
                .extracting(AdminReportModels.PlaceReportItem::reportId)
                .containsExactly(2L, 1L);
    }

    @Test
    void 리뷰와_신고가_없고_등록자가_탈퇴한_장소는_0과_null로_채운다() {
        Place place = PlaceFixtures.place(11L, "필동커피", NEAR_CAMPUS);
        ReflectionTestUtils.setField(place, "createdBy", null);
        given(placeRepository.findById(11L)).willReturn(Optional.of(place));
        given(placeReportRepository.findByPlaceIdOrderByIdAsc(11L)).willReturn(List.of());
        given(editHistoryRepository.findTop20ByPlaceIdOrderByIdDesc(11L)).willReturn(List.of());
        given(memberReader.read(anyCollection())).willReturn(Map.of());
        given(placeQueries.findRatingSummary(11L)).willReturn(RatingSummary.EMPTY);

        var detail = service.getPlace(11L);

        assertThat(detail.registrant()).isNull();
        assertThat(detail.reviewCount()).isZero();
        assertThat(detail.averageRating()).isNull();
        assertThat(detail.totalReportCount()).isZero();
        assertThat(detail.editHistories()).isEmpty();
        assertThat(detail.placeReports()).isEmpty();
    }

    @Test
    void 장소_신고_상세는_같은_조립을_쓰고_신고_전체는_오래된_순을_유지한다() {
        Place place = PlaceFixtures.place(10L, "동국반점", NEAR_CAMPUS);
        PlaceReport older = report(1L, 10L, 9L);
        PlaceReport newer = report(2L, 10L, 8L);
        given(placeReportRepository.findById(2L)).willReturn(Optional.of(newer));
        given(placeRepository.findById(10L)).willReturn(Optional.of(place));
        given(placeRepository.findAllById(List.of(10L))).willReturn(List.of(place));
        given(placeReportRepository.findByPlaceIdOrderByIdAsc(10L)).willReturn(List.of(older, newer));
        given(editHistoryRepository.findTop20ByPlaceIdOrderByIdDesc(10L)).willReturn(List.of());
        given(memberReader.read(anyCollection())).willReturn(Map.of(1L, REGISTRANT));

        var detail = service.getPlaceReport(2L);

        assertThat(detail.report().reportId()).isEqualTo(2L);
        assertThat(detail.registrant()).isEqualTo(REGISTRANT);
        assertThat(detail.place().name()).isEqualTo("동국반점");
        assertThat(detail.placeReports())
                .extracting(AdminReportModels.PlaceReportItem::reportId)
                .containsExactly(1L, 2L);
    }

    @Test
    void 없는_장소_상세는_PLACE404_1이다() {
        given(placeRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPlace(99L))
                .isInstanceOf(GeneralException.class)
                .extracting("code")
                .isEqualTo(PlaceErrorCode.PLACE_NOT_FOUND);
    }

    private static PlaceReport report(Long id, Long placeId, Long reporterId) {
        PlaceReport report = PlaceReport.submit(placeId, reporterId, PlaceReportReason.INAPPROPRIATE, null);
        ReflectionTestUtils.setField(report, "id", id);
        return report;
    }
}
