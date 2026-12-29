package com.donggree.club.internal.application;

import com.donggree.club.internal.application.exception.ClubErrorCode;
import com.donggree.club.internal.application.readmodel.ClubDetailReadModel;
import com.donggree.club.internal.application.readmodel.ClubListRow;
import com.donggree.club.internal.application.readmodel.ClubPageReadModel;
import com.donggree.club.internal.application.readmodel.ClubRecruitmentReadModel;
import com.donggree.club.internal.application.readmodel.ClubSitemapEntryReadModel;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubEditorRepository;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubImage;
import com.donggree.club.internal.domain.ClubImageRepository;
import com.donggree.club.internal.domain.ClubRecruitmentRepository;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.club.internal.domain.RecruitmentSelection;
import com.donggree.global.apiPayload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 동아리 쇼핑 조회(Query) 응용 서비스. 목록·상세는 비로그인도 조회한다(상세의 운영진 정보는 로그인 회원에게만). */
@Service
@RequiredArgsConstructor
public class ClubQueryService {

    private final ClubQueries clubQueries;
    private final ClubRepository clubRepository;
    private final ClubRecruitmentRepository recruitmentRepository;
    private final ClubEditorRepository editorRepository;
    private final ClubImageRepository imageRepository;
    private final ClubFavoriteRepository favoriteRepository;
    private final ClubClock clock;
    private final ClubImageUrls imageUrls;

    /** 필터·정렬을 적용한 목록을 12개씩 준다. */
    @Transactional(readOnly = true)
    public ClubPageReadModel getClubs(ClubSearch search, String cursor) {
        List<ClubListRow> visible =
                clubQueries.findListRows().stream().filter(row -> !row.hidden()).toList();
        Map<Long, Long> counts = search.sort() == ClubSort.FAVORITES ? clubQueries.findFavoriteCounts() : Map.of();
        return ClubCatalog.page(visible, search, decode(cursor), clock.now(), counts);
    }

    /** 검색 엔진용 사이트맵에 실을 동아리(목록에 보이는 모든 동아리, 숨긴 동아리 제외) ID와 정보 갱신 시각. */
    @Transactional(readOnly = true)
    public List<ClubSitemapEntryReadModel> getSitemapEntries() {
        return clubRepository.findAll(Sort.by("id")).stream()
                .filter(club -> !club.isHidden())
                .map(club -> new ClubSitemapEntryReadModel(club.getId(), club.getInfoUpdatedAt()))
                .toList();
    }

    private static ClubCursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) return null;
        try {
            return ClubCursor.decode(cursor);
        } catch (IllegalArgumentException exception) {
            throw new GeneralException(ClubErrorCode.INVALID_CURSOR);
        }
    }

    /**
     * 요청 회원이 이 동아리의 직접 수정 권한이 있으면 canEditDirectly가 true다.
     * 비로그인(memberId null)이면 운영진 이름·학과는 빈 목록으로 가린다(검색 노출 주소라 개인정보를 공개하지 않음).
     * 숨긴 동아리는 없는 동아리처럼 404다.
     */
    @Transactional(readOnly = true)
    public ClubDetailReadModel getClub(Long memberId, Long clubId) {
        Club club = clubRepository
                .findById(clubId)
                .filter(found -> !found.isHidden())
                .orElseThrow(() -> new GeneralException(ClubErrorCode.CLUB_NOT_FOUND));
        return detail(memberId, clubId, club);
    }

    /** 관리자 상세(수정 화면용). 숨긴 동아리도 보여준다. */
    @Transactional(readOnly = true)
    public ClubDetailReadModel getClubForAdmin(Long adminId, Long clubId) {
        Club club =
                clubRepository.findById(clubId).orElseThrow(() -> new GeneralException(ClubErrorCode.CLUB_NOT_FOUND));
        return detail(adminId, clubId, club);
    }

    private ClubDetailReadModel detail(Long memberId, Long clubId, Club club) {
        LocalDateTime now = clock.now();
        ClubRecruitmentReadModel latest = recruitmentRepository
                .findTopByClubIdOrderByIdDesc(clubId)
                .map(ClubRecruitmentReadModel::from)
                .orElse(null);
        RecruitmentSelection<ClubRecruitmentReadModel> selection = RecruitmentSelection.of(
                latest, latest == null ? null : latest.schedule(), club.getActivityEndDate(), now);
        List<ClubImage> images = imageRepository.findByClubIdOrderBySortOrderAsc(clubId);
        return new ClubDetailReadModel(
                club.getId(),
                club.getName(),
                club.getAffiliation(),
                club.sortedFields(),
                club.getRegistration(),
                club.activity().confirmedOn(now.toLocalDate()),
                club.getTotalMemberCount(),
                club.getFoundedDate(),
                selection.current(),
                club.getDescription(),
                club.getGeneration(),
                club.getActivityStartDate(),
                club.getActivityEndDate(),
                club.getRoomLocation(),
                club.getGenerationMemberCount(),
                images.stream()
                        .map(image -> new ClubDetailReadModel.Image(image.getId(), imageUrls.of(image)))
                        .toList(),
                images.stream()
                        .filter(ClubImage::isRepresentative)
                        .map(ClubImage::getId)
                        .findFirst()
                        .orElse(null),
                selection.previous(),
                memberId == null ? List.of() : club.getOfficers(),
                club.getLinks(),
                editorRepository.canEdit(clubId, memberId),
                club.firstRegistrationRewardAvailable(),
                favoriteRepository.countByClubId(clubId),
                club.getInfoUpdatedAt());
    }
}
