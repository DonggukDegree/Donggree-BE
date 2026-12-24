package com.donggree.club.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.club.event.ClubRecruitmentNoticeEvent;
import com.donggree.club.internal.application.ClubRecruitmentNoticeService;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubFavorite;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubFixtures;
import com.donggree.club.internal.domain.ClubRecruitment;
import com.donggree.club.internal.domain.ClubRecruitmentRepository;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.club.internal.domain.enums.ClubRegistration;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class})
class ClubRecruitmentNoticePersistenceTest {

    private static final LocalDateTime TODAY = LocalDateTime.of(2026, 12, 23, 0, 0);

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private ClubRecruitmentRepository recruitmentRepository;

    @Autowired
    private ClubFavoriteRepository favoriteRepository;

    @Test
    void 찜한_회원에게만_오늘_시작과_내일_마감을_알린다() {
        Long starting = club("오늘 시작", TODAY.plusHours(18), TODAY.plusDays(9));
        Long closing = club("내일 마감", TODAY.minusDays(3), TODAY.plusDays(1).plusHours(23));
        Long midnight = club("모레 0시 마감", TODAY.minusDays(3), TODAY.plusDays(2));
        Long closingToday = club("오늘 마감", TODAY.minusDays(3), TODAY.plusHours(23));
        Long replaced = club("새 모집으로 바뀜", TODAY.minusDays(3), TODAY.plusDays(1).plusHours(1));
        recruitmentRepository.save(
                ClubRecruitment.open(replaced, ClubFixtures.period(TODAY.plusDays(5), TODAY.plusDays(9))));
        Long hidden = club("숨김", TODAY.minusDays(3), TODAY.plusDays(1).plusHours(1));
        clubRepository.findById(hidden).orElseThrow().hide(TODAY);
        club("찜 없음", TODAY.plusHours(18), TODAY.plusDays(9));
        for (Long clubId : List.of(starting, closing, midnight, closingToday, replaced, hidden)) {
            favoriteRepository.save(ClubFavorite.of(7L, clubId, TODAY));
        }
        favoriteRepository.saveAndFlush(ClubFavorite.of(8L, closing, TODAY));

        List<Object> events = new ArrayList<>();
        new ClubRecruitmentNoticeService(
                        recruitmentRepository,
                        clubRepository,
                        favoriteRepository,
                        events::add,
                        () -> TODAY.plusHours(10))
                .publishTodayNotices();

        assertThat(events)
                .map(ClubRecruitmentNoticeEvent.class::cast)
                .extracting(event -> event.memberId() + " " + event.clubName() + " " + event.closing())
                .containsExactlyInAnyOrder("7 오늘 시작 false", "7 내일 마감 true", "8 내일 마감 true", "7 모레 0시 마감 true");
    }

    private Long club(String name, LocalDateTime startsAt, LocalDateTime endsAt) {
        Long id = clubRepository
                .saveAndFlush(Club.register(ClubFixtures.profile(name), ClubRegistration.OFFICIAL, TODAY))
                .getId();
        recruitmentRepository.saveAndFlush(ClubRecruitment.open(id, ClubFixtures.period(startsAt, endsAt)));
        return id;
    }
}
