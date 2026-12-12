package com.donggree.place.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.place.internal.application.exception.PlaceErrorCode;
import com.donggree.place.internal.domain.PlaceBookmark;
import com.donggree.place.internal.domain.PlaceBookmarkRepository;
import com.donggree.place.internal.domain.PlaceRepository;
import com.donggree.place.internal.domain.enums.PlaceStatus;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 장소 북마크. 로그인 회원 누구나 쓰고 본인 것만 보며, 저장·해제는 여러 번 보내도 결과가 같다(멱등).
 * 북마크 목록 조회와 응집해 한 서비스로 둔다.
 */
@Service
@RequiredArgsConstructor
public class PlaceBookmarkService {

    private final PlaceBookmarkRepository bookmarkRepository;
    private final PlaceRepository placeRepository;

    @Transactional(readOnly = true)
    public List<Long> getBookmarkedPlaceIds(Long memberId) {
        return bookmarkRepository.findVisiblePlaceIds(memberId);
    }

    @Transactional
    public void add(Long memberId, Long placeId) {
        // 숨긴 장소는 없는 장소처럼 북마크할 수 없다(기존 북마크는 남기고 목록에서만 뺀다).
        if (placeRepository.findByIdAndStatus(placeId, PlaceStatus.VISIBLE).isEmpty()) {
            throw new GeneralException(PlaceErrorCode.PLACE_NOT_FOUND);
        }
        if (bookmarkRepository.existsById(new PlaceBookmark.Key(memberId, placeId))) return;
        try {
            bookmarkRepository.saveAndFlush(PlaceBookmark.of(memberId, placeId, LocalDateTime.now()));
        } catch (DataIntegrityViolationException exception) {
            // 같은 북마크가 동시에 들어오면 먼저 저장된 것을 그대로 둔다.
        }
    }

    @Transactional
    public void remove(Long memberId, Long placeId) {
        bookmarkRepository.deleteById(new PlaceBookmark.Key(memberId, placeId));
    }
}
