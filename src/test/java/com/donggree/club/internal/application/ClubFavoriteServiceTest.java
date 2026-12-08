package com.donggree.club.internal.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubFavorite;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubFixtures;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.club.internal.domain.enums.ClubRegistration;
import com.donggree.global.apiPayload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ClubFavoriteServiceTest {

    private final ClubFavoriteRepository favorites = mock(ClubFavoriteRepository.class);
    private final ClubRepository clubs = mock(ClubRepository.class);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 12, 0);

    private final ClubFavoriteService service = new ClubFavoriteService(favorites, clubs, () -> NOW);

    @Test
    void 없거나_숨긴_동아리는_찜할_수_없고_이미_찜했으면_다시_저장하지_않는다() {
        Club hidden = club();
        hidden.hide(NOW);
        given(clubs.findById(9L)).willReturn(Optional.empty());
        given(clubs.findById(2L)).willReturn(Optional.of(hidden));
        given(clubs.findById(1L)).willReturn(Optional.of(club()));
        given(favorites.existsById(new ClubFavorite.Key(7L, 1L))).willReturn(true);

        assertThatThrownBy(() -> service.add(7L, 9L)).isInstanceOf(GeneralException.class);
        assertThatThrownBy(() -> service.add(7L, 2L)).isInstanceOf(GeneralException.class);
        service.add(7L, 1L);

        verify(favorites, never()).saveAndFlush(any());
    }

    private static Club club() {
        return Club.register(ClubFixtures.profile("소리마루"), ClubRegistration.OFFICIAL, NOW);
    }

    @Test
    void 찜_해제는_없어도_그대로_끝난다() {
        service.remove(7L, 1L);

        verify(favorites).deleteById(new ClubFavorite.Key(7L, 1L));
    }
}
