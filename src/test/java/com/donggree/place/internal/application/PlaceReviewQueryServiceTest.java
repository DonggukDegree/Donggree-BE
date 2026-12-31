package com.donggree.place.internal.application;

import static com.donggree.place.internal.domain.PlaceFixtures.NEAR_CAMPUS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.FeatureFlags;
import com.donggree.place.internal.application.readmodel.PlaceReviewPageReadModel;
import com.donggree.place.internal.application.readmodel.PlaceReviewReadModel;
import com.donggree.place.internal.domain.PlaceFixtures;
import com.donggree.place.internal.domain.PlaceRepository;
import com.donggree.place.internal.domain.PlaceReview;
import com.donggree.place.internal.domain.PlaceReviewRepository;
import com.donggree.place.internal.domain.enums.PlaceStatus;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.user.MemberProfile;
import com.donggree.user.UserLookupService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class PlaceReviewQueryServiceTest {

    private static final Long MEMBER_ID = 7L;
    private static final Long PLACE_ID = 10L;

    private final PlaceRepository placeRepository = mock(PlaceRepository.class);
    private final PlaceReviewRepository reviewRepository = mock(PlaceReviewRepository.class);
    private final PlaceQueries placeQueries = mock(PlaceQueries.class);
    private final UserLookupService userLookupService = mock(UserLookupService.class);
    private final TranscriptLookupService transcriptLookupService = mock(TranscriptLookupService.class);
    private final PlaceReviewQueryService service = serviceWith(new FeatureFlags(Map.of()));

    private PlaceReviewQueryService serviceWith(FeatureFlags flags) {
        return new PlaceReviewQueryService(
                placeRepository, reviewRepository, placeQueries, userLookupService, transcriptLookupService, flags);
    }

    @BeforeEach
    void setUp() {
        given(placeRepository.findByIdAndStatus(PLACE_ID, PlaceStatus.VISIBLE))
                .willReturn(Optional.of(PlaceFixtures.place(PLACE_ID, "동국반점", NEAR_CAMPUS)));
        given(userLookupService.findProfiles(any()))
                .willReturn(Map.of(100L, new MemberProfile(100L, "김아코", null, false)));
    }

    @Test
    void 열한_건을_받아_열_건과_다음_커서를_돌려준다() {
        List<PlaceReview> fetched = LongStream.rangeClosed(1, 11)
                .mapToObj(n -> review(200 - n, 100 + n))
                .toList();
        given(placeQueries.findListedReviews(PLACE_ID, null, 11)).willReturn(fetched);

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, null);

        assertThat(page.reviews()).hasSize(10);
        assertThat(page.nextCursor()).isEqualTo(190L);
        assertThat(page.myReview()).isNull();
    }

    @Test
    void 마지막_페이지는_커서가_없고_탈퇴_작성자는_닉네임이_null이다() {
        PlaceReview anonymized = review(150, 100);
        ReflectionTestUtils.setField(anonymized, "authorId", null);
        given(placeQueries.findListedReviews(PLACE_ID, 160L, 11)).willReturn(List.of(review(155, 100), anonymized));

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, 160L);

        assertThat(page.nextCursor()).isNull();
        assertThat(page.reviews())
                .extracting(PlaceReviewReadModel::authorNickname)
                .containsExactly("김아코", null);
    }

    @Test
    void 작성자_성장_단계는_이수_학기로_정하고_탈퇴_작성자는_null이다() {
        PlaceReviewQueryService service = serviceWith(new FeatureFlags(Map.of("pwa", true)));
        PlaceReview withdrawn = review(151, 999);
        given(userLookupService.findProfiles(any()))
                .willReturn(Map.of(
                        101L, new MemberProfile(101L, "삼학년", null, false),
                        102L, new MemberProfile(102L, "성적표없음", null, false),
                        103L, new MemberProfile(103L, "교직원", null, true)));
        given(transcriptLookupService.findCompletedSemestersByMemberIds(any())).willReturn(Map.of(101L, 5));
        given(placeQueries.findListedReviews(PLACE_ID, null, 11))
                .willReturn(List.of(review(154, 101), review(153, 102), review(152, 103), withdrawn));

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, null);

        assertThat(page.reviews())
                .extracting(PlaceReviewReadModel::authorGrowthStage)
                .containsExactly(3, 1, 4, null);
    }

    @Test
    void PWA_출시_전에는_목록과_내_리뷰에서_학기를_조회하지_않고_성장_단계를_생략한다() {
        PlaceReview mine = review(170, MEMBER_ID);
        given(userLookupService.findProfiles(any()))
                .willReturn(Map.of(
                        MEMBER_ID,
                        new MemberProfile(MEMBER_ID, "학생", null, false),
                        103L,
                        new MemberProfile(103L, "교직원", null, true)));
        given(placeQueries.findListedReviews(PLACE_ID, null, 11)).willReturn(List.of(mine, review(169, 103)));
        given(reviewRepository.findByPlaceIdAndAuthorIdAndDeletedAtIsNull(PLACE_ID, MEMBER_ID))
                .willReturn(Optional.of(mine));

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, null);
        PlaceReviewPageReadModel guest = service.getReviews(null, PLACE_ID, null);

        assertThat(page.myReview().authorGrowthStage()).isNull();
        assertThat(page.reviews()).allMatch(review -> review.authorGrowthStage() == null);
        assertThat(guest.reviews()).allMatch(review -> review.authorGrowthStage() == null);
        then(transcriptLookupService).shouldHaveNoInteractions();
    }

    @Test
    void 내_리뷰는_숨겨졌어도_따로_돌려주고_목록에서는_mine으로_표시한다() {
        PlaceReview mine = review(170, MEMBER_ID);
        mine.hide();
        given(placeQueries.findListedReviews(PLACE_ID, null, 11)).willReturn(List.of(review(180, MEMBER_ID)));
        given(reviewRepository.findByPlaceIdAndAuthorIdAndDeletedAtIsNull(PLACE_ID, MEMBER_ID))
                .willReturn(Optional.of(mine));

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, null);

        assertThat(page.reviews().getFirst().mine()).isTrue();
        assertThat(page.myReview().id()).isEqualTo(170L);
        assertThat(page.myReview().hidden()).isTrue();
    }

    @Test
    void 목록의_숨긴_리뷰는_자리는_지키되_본문과_별점을_비운다() {
        PlaceReview hidden = review(185, 100);
        hidden.hide();
        given(placeQueries.findListedReviews(PLACE_ID, null, 11)).willReturn(List.of(hidden, review(184, 100)));

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, null);

        assertThat(page.myReview()).isNull();
        then(reviewRepository).should().findByPlaceIdAndAuthorIdAndDeletedAtIsNull(PLACE_ID, MEMBER_ID);
        then(reviewRepository).should(never()).findByPlaceIdAndAuthorIdAndDeletedAtIsNull(PLACE_ID, 100L);
        PlaceReviewReadModel masked = page.reviews().getFirst();
        assertThat(masked.hidden()).isTrue();
        assertThat(masked.mine()).isFalse();
        assertThat(masked.content()).isNull();
        assertThat(masked.rating()).isNull();
        assertThat(masked.authorNickname()).isEqualTo("김아코");
        assertThat(page.reviews().get(1).content()).isEqualTo("짜장면이 맛있고 양이 많아요");
        assertThat(page.reviews().get(1).rating()).isEqualTo(4);
    }

    @Test
    void 숨겨진_내_리뷰는_myReview에서_본문까지_돌려준다() {
        PlaceReview mine = review(170, MEMBER_ID);
        mine.hide();
        given(placeQueries.findListedReviews(PLACE_ID, null, 11)).willReturn(List.of());
        given(reviewRepository.findByPlaceIdAndAuthorIdAndDeletedAtIsNull(PLACE_ID, MEMBER_ID))
                .willReturn(Optional.of(mine));

        PlaceReviewPageReadModel page = service.getReviews(MEMBER_ID, PLACE_ID, null);

        assertThat(page.myReview().content()).isEqualTo("짜장면이 맛있고 양이 많아요");
        assertThat(page.myReview().rating()).isEqualTo(4);
    }

    @Test
    void 비로그인은_mine과_myReview_없이_같은_목록을_보고_숨긴_리뷰도_똑같이_가린다() {
        PlaceReview hidden = review(185, 100);
        hidden.hide();
        PlaceReview withdrawn = review(184, 100);
        ReflectionTestUtils.setField(withdrawn, "authorId", null);
        given(placeQueries.findListedReviews(PLACE_ID, null, 11)).willReturn(List.of(hidden, withdrawn));

        PlaceReviewPageReadModel page = service.getReviews(null, PLACE_ID, null);

        assertThat(page.myReview()).isNull();
        assertThat(page.reviews()).extracting(PlaceReviewReadModel::mine).containsExactly(false, false);
        assertThat(page.reviews().getFirst().hidden()).isTrue();
        assertThat(page.reviews().getFirst().content()).isNull();
        assertThat(page.reviews().getFirst().rating()).isNull();
        // null 작성자로 내 리뷰를 찾으면 탈퇴 회원 리뷰가 잡히므로 조회 자체를 하지 않는다.
        then(reviewRepository).should(never()).findByPlaceIdAndAuthorIdAndDeletedAtIsNull(any(), any());
    }

    @Test
    void 비로그인도_없거나_숨긴_장소는_404다() {
        given(placeRepository.findByIdAndStatus(PLACE_ID, PlaceStatus.VISIBLE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getReviews(null, PLACE_ID, null)).isInstanceOf(GeneralException.class);
    }

    @Test
    void 없거나_숨긴_장소는_404다() {
        given(placeRepository.findByIdAndStatus(PLACE_ID, PlaceStatus.VISIBLE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getReviews(MEMBER_ID, PLACE_ID, null)).isInstanceOf(GeneralException.class);
    }

    private static PlaceReview review(long id, long authorId) {
        PlaceReview review = PlaceReview.write(PLACE_ID, authorId, 4, "짜장면이 맛있고 양이 많아요");
        ReflectionTestUtils.setField(review, "id", id);
        return review;
    }
}
