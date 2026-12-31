package com.donggree.club.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.donggree.club.internal.application.exception.ClubErrorCode;
import com.donggree.club.internal.application.readmodel.ClubDetailReadModel;
import com.donggree.club.internal.application.readmodel.ClubListRow;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubEditorRepository;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubFixtures;
import com.donggree.club.internal.domain.ClubImageRepository;
import com.donggree.club.internal.domain.ClubRecruitment;
import com.donggree.club.internal.domain.ClubRecruitmentRepository;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.club.internal.domain.enums.ClubAffiliation;
import com.donggree.club.internal.domain.enums.ClubField;
import com.donggree.club.internal.domain.enums.ClubRegistration;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.storage.ImageUrls;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class ClubQueryServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 2, 12, 0);

    private final ClubQueries queries = mock(ClubQueries.class);
    private final ClubRepository clubs = mock(ClubRepository.class);
    private final ClubRecruitmentRepository recruitments = mock(ClubRecruitmentRepository.class);
    private final ClubEditorRepository editors = mock(ClubEditorRepository.class);
    private final ClubImageRepository images = mock(ClubImageRepository.class);
    private final ClubFavoriteRepository favorites = mock(ClubFavoriteRepository.class);
    private final ClubQueryService service = new ClubQueryService(
            queries,
            clubs,
            recruitments,
            editors,
            images,
            favorites,
            () -> NOW,
            new ClubImageUrls(new ImageUrls(ImageUrls.API_PATH)));

    @Test
    void 없는_동아리는_404다() {
        given(clubs.findById(9L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getClub(7L, 9L))
                .isInstanceOfSatisfying(GeneralException.class, exception -> assertThat(exception.getCode())
                        .isEqualTo(ClubErrorCode.CLUB_NOT_FOUND));
    }

    @Test
    void 숨긴_동아리는_회원_상세와_목록_사이트맵에서_빠지고_관리자_상세로만_보인다() {
        Club hidden = Club.register(ClubFixtures.profile("소리마루"), ClubRegistration.OFFICIAL, NOW.minusYears(1));
        hidden.hide(NOW);
        given(clubs.findById(1L)).willReturn(Optional.of(hidden));
        given(clubs.findAll(Sort.by("id"))).willReturn(List.of(hidden));
        given(queries.findListRows()).willReturn(List.of(listRow(1L, true), listRow(2L, false)));

        assertThatThrownBy(() -> service.getClub(7L, 1L))
                .isInstanceOfSatisfying(GeneralException.class, exception -> assertThat(exception.getCode())
                        .isEqualTo(ClubErrorCode.CLUB_NOT_FOUND));
        assertThat(service.getClubForAdmin(1L, 1L).name()).isEqualTo("소리마루");
        assertThat(service.getSitemapEntries()).isEmpty();
        assertThat(service.getClubs(new ClubSearch(null, null, null, null, null), null)
                        .clubs())
                .extracting(summary -> summary.id())
                .containsExactly(2L);
    }

    private static ClubListRow listRow(long id, boolean hidden) {
        return new ClubListRow(
                id,
                "동아리" + id,
                ClubAffiliation.CENTRAL,
                List.of(ClubField.PERFORMANCE),
                ClubRegistration.OFFICIAL,
                null,
                null,
                null,
                NOW.minusDays(1),
                null,
                null,
                List.of(),
                null,
                null,
                hidden);
    }

    @Test
    void 기수_활동이_끝난_뒤_마감된_모집은_지난_모집으로_준다() {
        Club club = Club.register(ClubFixtures.profile("소리마루"), ClubRegistration.OFFICIAL, NOW.minusYears(1));
        ClubRecruitment closed =
                ClubRecruitment.open(1L, ClubFixtures.period(NOW.minusMonths(12), NOW.minusMonths(11)));
        given(clubs.findById(1L)).willReturn(Optional.of(club));
        given(recruitments.findTopByClubIdOrderByIdDesc(1L)).willReturn(Optional.of(closed));

        given(editors.canEdit(1L, 7L)).willReturn(true);
        given(favorites.countByClubId(1L)).willReturn(10L);

        ClubDetailReadModel detail = service.getClub(7L, 1L);

        assertThat(detail.recruitment()).isNull();
        assertThat(detail.previousRecruitment().generation()).isEqualTo(25);
        assertThat(detail.activityConfirmed()).isFalse();
        assertThat(detail.canEditDirectly()).isTrue();
        assertThat(detail.favoriteCount()).isEqualTo(10L);
        assertThat(detail.images()).isEmpty();
    }

    @Test
    void 비로그인_상세는_운영진_이름_학과를_가리고_로그인_회원에게만_보여준다() {
        Club club = Club.register(ClubFixtures.profile("소리마루"), ClubRegistration.OFFICIAL, NOW.minusYears(1));
        given(clubs.findById(1L)).willReturn(Optional.of(club));

        ClubDetailReadModel guest = service.getClub(null, 1L);
        ClubDetailReadModel member = service.getClub(7L, 1L);

        assertThat(guest.officers()).isEmpty();
        assertThat(guest.canEditDirectly()).isFalse();
        assertThat(guest.name()).isEqualTo("소리마루");
        assertThat(member.officers()).extracting(officer -> officer.name()).containsExactly("김동글");
    }

    @Test
    void 사이트맵은_모든_동아리의_ID와_정보_갱신_시각을_ID순으로_준다() {
        Club first = Club.register(ClubFixtures.profile("소리마루"), ClubRegistration.OFFICIAL, NOW.minusYears(1));
        org.springframework.test.util.ReflectionTestUtils.setField(first, "id", 1L);
        given(clubs.findAll(Sort.by("id"))).willReturn(List.of(first));

        assertThat(service.getSitemapEntries())
                .containsExactly(new com.donggree.club.internal.application.readmodel.ClubSitemapEntryReadModel(
                        1L, first.getInfoUpdatedAt()));
    }

    @Test
    void 형식이_맞지_않는_커서는_400이다() {
        given(queries.findListRows()).willReturn(List.of());

        assertThatThrownBy(() -> service.getClubs(new ClubSearch(null, null, null, null, null), "%%%"))
                .isInstanceOfSatisfying(GeneralException.class, exception -> assertThat(exception.getCode())
                        .isEqualTo(ClubErrorCode.INVALID_CURSOR));
    }
}
