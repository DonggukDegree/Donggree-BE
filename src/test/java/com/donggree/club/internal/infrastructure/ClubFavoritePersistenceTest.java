package com.donggree.club.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubFavorite;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubFixtures;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.club.internal.domain.enums.ClubRegistration;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class})
class ClubFavoritePersistenceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 12, 0);

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private ClubFavoriteRepository favoriteRepository;

    @Test
    void 최근_찜한_순으로_동아리_ID를_주고_동아리별_찜_수를_세며_탈퇴하면_지운다() {
        Long band = save("소리마루");
        Long book = save("책갈피");
        favoriteRepository.saveAndFlush(ClubFavorite.of(7L, band, NOW));
        favoriteRepository.saveAndFlush(ClubFavorite.of(7L, book, NOW.plusMinutes(1)));
        favoriteRepository.saveAndFlush(ClubFavorite.of(8L, band, NOW));

        assertThat(favoriteRepository.findClubIds(7L)).containsExactly(book, band);
        assertThat(favoriteRepository.countByClubId(band)).isEqualTo(2);
        assertThat(favoriteRepository.deleteByMember(7L)).isEqualTo(2);
        assertThat(favoriteRepository.countByClubId(band)).isEqualTo(1);
        assertThat(favoriteRepository.findClubIds(7L)).isEmpty();
        assertThat(favoriteRepository.findClubIds(8L)).containsExactly(band);
    }

    @Test
    void 숨긴_동아리는_찜_목록에서_빠지고_숨김_해제하면_다시_보인다() {
        Long band = save("소리마루");
        Long book = save("책갈피");
        favoriteRepository.saveAndFlush(ClubFavorite.of(7L, band, NOW));
        favoriteRepository.saveAndFlush(ClubFavorite.of(7L, book, NOW.plusMinutes(1)));

        Club hidden = clubRepository.findById(book).orElseThrow();
        hidden.hide(NOW);
        clubRepository.saveAndFlush(hidden);
        assertThat(favoriteRepository.findClubIds(7L)).containsExactly(band);
        assertThat(favoriteRepository.count()).isEqualTo(2);

        hidden.unhide();
        clubRepository.saveAndFlush(hidden);
        assertThat(favoriteRepository.findClubIds(7L)).containsExactly(book, band);
    }

    private Long save(String name) {
        return clubRepository
                .saveAndFlush(Club.register(ClubFixtures.profile(name), ClubRegistration.OFFICIAL, NOW))
                .getId();
    }
}
