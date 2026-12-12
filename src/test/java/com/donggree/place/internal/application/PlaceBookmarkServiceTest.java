package com.donggree.place.internal.application;

import static com.donggree.place.internal.domain.PlaceFixtures.NEAR_CAMPUS;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.place.internal.domain.PlaceBookmark;
import com.donggree.place.internal.domain.PlaceBookmarkRepository;
import com.donggree.place.internal.domain.PlaceFixtures;
import com.donggree.place.internal.domain.PlaceRepository;
import com.donggree.place.internal.domain.enums.PlaceStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlaceBookmarkServiceTest {

    private final PlaceBookmarkRepository bookmarks = mock(PlaceBookmarkRepository.class);
    private final PlaceRepository places = mock(PlaceRepository.class);
    private final PlaceBookmarkService service = new PlaceBookmarkService(bookmarks, places);

    @Test
    void 없거나_숨긴_장소는_북마크할_수_없고_이미_북마크했으면_다시_저장하지_않는다() {
        given(places.findByIdAndStatus(9L, PlaceStatus.VISIBLE)).willReturn(Optional.empty());
        given(places.findByIdAndStatus(1L, PlaceStatus.VISIBLE))
                .willReturn(Optional.of(PlaceFixtures.place(1L, "동국반점", NEAR_CAMPUS)));
        given(bookmarks.existsById(new PlaceBookmark.Key(7L, 1L))).willReturn(true);

        assertThatThrownBy(() -> service.add(7L, 9L)).isInstanceOf(GeneralException.class);
        service.add(7L, 1L);

        verify(bookmarks, never()).saveAndFlush(any());
    }

    @Test
    void 처음_북마크하면_저장한다() {
        given(places.findByIdAndStatus(1L, PlaceStatus.VISIBLE))
                .willReturn(Optional.of(PlaceFixtures.place(1L, "동국반점", NEAR_CAMPUS)));

        service.add(7L, 1L);

        verify(bookmarks).saveAndFlush(any(PlaceBookmark.class));
    }

    @Test
    void 북마크_해제는_없어도_그대로_끝난다() {
        service.remove(7L, 1L);

        verify(bookmarks).deleteById(new PlaceBookmark.Key(7L, 1L));
    }
}
