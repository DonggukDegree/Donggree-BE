package com.donggree.club.internal.application.admin;

import com.donggree.club.internal.application.ClubClock;
import com.donggree.club.internal.application.exception.ClubErrorCode;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.global.apiPayload.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 동아리 숨김·숨김 해제(Command) 응용 서비스.
 *
 * <p>숨긴 동아리는 회원 화면(목록·상세·찜 목록·사이트맵)에서 빠지고 찜·정보 수정·모집 요청을 받지 않는다. 정보·사진·모집·찜·직접 수정
 * 권한·요청 내역은 지우지 않으므로 숨김 해제하면 그대로 돌아온다. 여러 번 보내도 결과가 같다.
 */
@Service
@RequiredArgsConstructor
public class AdminClubVisibilityService {

    private final ClubRepository clubRepository;
    private final ClubClock clock;

    @Transactional
    public void changeHidden(Long clubId, boolean hidden) {
        Club club =
                clubRepository.findById(clubId).orElseThrow(() -> new GeneralException(ClubErrorCode.CLUB_NOT_FOUND));
        if (hidden) club.hide(clock.now());
        else club.unhide();
    }
}
