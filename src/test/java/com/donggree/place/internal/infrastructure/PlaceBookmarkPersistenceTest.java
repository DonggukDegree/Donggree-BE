package com.donggree.place.internal.infrastructure;

import static com.donggree.place.internal.domain.PlaceFixtures.NEAR_CAMPUS;
import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.place.internal.domain.Place;
import com.donggree.place.internal.domain.PlaceBookmark;
import com.donggree.place.internal.domain.PlaceBookmarkRepository;
import com.donggree.place.internal.domain.PlaceFixtures;
import com.donggree.place.internal.domain.PlaceRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class})
class PlaceBookmarkPersistenceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 12, 0);

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private PlaceBookmarkRepository bookmarkRepository;

    @Test
    void 최근_북마크한_순으로_본인_장소_ID만_주고_탈퇴하면_지운다() {
        Long noodle = save("동국반점");
        Long cafe = save("필동커피");
        bookmarkRepository.saveAndFlush(PlaceBookmark.of(7L, noodle, NOW));
        bookmarkRepository.saveAndFlush(PlaceBookmark.of(7L, cafe, NOW.plusMinutes(1)));
        bookmarkRepository.saveAndFlush(PlaceBookmark.of(8L, noodle, NOW));

        assertThat(bookmarkRepository.findVisiblePlaceIds(7L)).containsExactly(cafe, noodle);
        assertThat(bookmarkRepository.findVisiblePlaceIds(8L)).containsExactly(noodle);
        assertThat(bookmarkRepository.deleteByMember(7L)).isEqualTo(2);
        assertThat(bookmarkRepository.findVisiblePlaceIds(7L)).isEmpty();
        assertThat(bookmarkRepository.findVisiblePlaceIds(8L)).containsExactly(noodle);
    }

    @Test
    void 숨긴_장소는_북마크_목록에서_빠지고_숨김_해제하면_다시_보인다() {
        Long noodle = save("동국반점");
        Long cafe = save("필동커피");
        bookmarkRepository.saveAndFlush(PlaceBookmark.of(7L, noodle, NOW));
        bookmarkRepository.saveAndFlush(PlaceBookmark.of(7L, cafe, NOW.plusMinutes(1)));

        Place hidden = placeRepository.findById(cafe).orElseThrow();
        hidden.hide();
        placeRepository.saveAndFlush(hidden);
        assertThat(bookmarkRepository.findVisiblePlaceIds(7L)).containsExactly(noodle);
        assertThat(bookmarkRepository.count()).isEqualTo(2);

        hidden.show();
        placeRepository.saveAndFlush(hidden);
        assertThat(bookmarkRepository.findVisiblePlaceIds(7L)).containsExactly(cafe, noodle);
    }

    private Long save(String name) {
        return placeRepository
                .saveAndFlush(Place.register(PlaceFixtures.registration(name, NEAR_CAMPUS)))
                .getId();
    }
}
