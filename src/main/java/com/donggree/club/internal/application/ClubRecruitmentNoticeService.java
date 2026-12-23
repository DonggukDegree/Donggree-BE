package com.donggree.club.internal.application;

import com.donggree.club.event.ClubRecruitmentNoticeEvent;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubRecruitment;
import com.donggree.club.internal.domain.ClubRecruitmentRepository;
import com.donggree.club.internal.domain.ClubRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 찜한 회원에게 알릴 모집(오늘 시작, 내일 마감)을 찾아 이벤트로 발행한다. */
@Service
@RequiredArgsConstructor
public class ClubRecruitmentNoticeService {

    private final ClubRecruitmentRepository recruitmentRepository;
    private final ClubRepository clubRepository;
    private final ClubFavoriteRepository favoriteRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ClubClock clock;

    @Transactional
    public void publishTodayNotices() {
        LocalDateTime today = clock.now().toLocalDate().atStartOfDay();
        recruitmentRepository
                .findStarting(today, today.plusDays(1))
                .forEach(recruitment -> publish(recruitment, false));
        // 마감은 제외 시각이라 모레 0시 마감도 내일까지 모집이다.
        recruitmentRepository
                .findEnding(today.plusDays(1), today.plusDays(2))
                .forEach(recruitment -> publish(recruitment, true));
    }

    private void publish(ClubRecruitment recruitment, boolean closing) {
        Club club = clubRepository.findById(recruitment.getClubId()).orElseThrow();
        favoriteRepository
                .findMemberIds(club.getId())
                .forEach(memberId -> eventPublisher.publishEvent(new ClubRecruitmentNoticeEvent(
                        memberId, club.getId(), recruitment.getId(), club.getName(), closing)));
    }
}
