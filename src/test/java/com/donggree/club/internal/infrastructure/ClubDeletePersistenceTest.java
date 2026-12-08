package com.donggree.club.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.donggree.club.internal.application.ClubImageUrls;
import com.donggree.club.internal.application.ClubPhotoBinder;
import com.donggree.club.internal.application.admin.AdminClubDeleteService;
import com.donggree.club.internal.application.exception.ClubErrorCode;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubEditor;
import com.donggree.club.internal.domain.ClubEditorRepository;
import com.donggree.club.internal.domain.ClubFavorite;
import com.donggree.club.internal.domain.ClubFavoriteRepository;
import com.donggree.club.internal.domain.ClubFixtures;
import com.donggree.club.internal.domain.ClubImage;
import com.donggree.club.internal.domain.ClubImageRepository;
import com.donggree.club.internal.domain.ClubPhotos;
import com.donggree.club.internal.domain.ClubRecruitment;
import com.donggree.club.internal.domain.ClubRecruitmentRepository;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.club.internal.domain.ClubRequest;
import com.donggree.club.internal.domain.ClubRequestPayload;
import com.donggree.club.internal.domain.ClubRequestRepository;
import com.donggree.club.internal.domain.ClubRequester;
import com.donggree.club.internal.domain.ImageFormat;
import com.donggree.club.internal.domain.enums.ClubImagePurpose;
import com.donggree.club.internal.domain.enums.ClubRegistration;
import com.donggree.club.internal.domain.enums.ClubRequesterRole;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.global.storage.ImageStorage;
import com.donggree.global.storage.ImageUrls;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@DataJpaTest
@Import({
    JpaAuditingConfig.class,
    QueryDslConfig.class,
    ClubPhotoBinder.class,
    ClubImageUrls.class,
    ImageUrls.class,
    AdminClubDeleteService.class
})
class ClubDeletePersistenceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 12, 0);

    @Autowired
    private AdminClubDeleteService deleteService;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private ClubImageRepository imageRepository;

    @Autowired
    private ClubPhotoBinder photoBinder;

    @Autowired
    private ClubRecruitmentRepository recruitmentRepository;

    @Autowired
    private ClubEditorRepository editorRepository;

    @Autowired
    private ClubFavoriteRepository favoriteRepository;

    @Autowired
    private ClubRequestRepository requestRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private ImageStorage storage;

    @Test
    void 동아리와_분야_모집_요청_권한_찜_사진을_함께_지우고_다른_동아리는_남긴다() {
        Club club = clubRepository.saveAndFlush(
                Club.register(ClubFixtures.profile("소리마루"), ClubRegistration.OFFICIAL, NOW));
        Club other =
                clubRepository.saveAndFlush(Club.register(ClubFixtures.profile("책갈피"), ClubRegistration.OFFICIAL, NOW));
        ClubImage first = upload();
        ClubImage second = upload();
        ClubImage otherPhoto = upload();
        photoBinder.bind(club.getId(), new ClubPhotos(List.of(first.getId(), second.getId()), first.getId()));
        photoBinder.bind(other.getId(), new ClubPhotos(List.of(otherPhoto.getId()), otherPhoto.getId()));
        recruitmentRepository.saveAndFlush(ClubRecruitment.open(club.getId(), ClubFixtures.alwaysOpen()));
        editorRepository.saveAndFlush(ClubEditor.grant(club.getId(), 7L, NOW));
        favoriteRepository.saveAndFlush(ClubFavorite.of(7L, club.getId(), NOW));
        favoriteRepository.saveAndFlush(ClubFavorite.of(7L, other.getId(), NOW));
        ClubRequestPayload payload = ClubRequestPayload.of(ClubFixtures.profile("소리마루"), ClubPhotos.NONE);
        requestRepository.saveAndFlush(ClubRequest.edit(club, 7L, requester(), payload, payload));
        entityManager.flush();
        entityManager.clear();

        deleteService.delete(club.getId());
        entityManager.clear();

        assertThat(count("club", club.getId())).isZero();
        assertThat(count("club_field", club.getId())).isZero();
        assertThat(count("club_recruitment", club.getId())).isZero();
        assertThat(count("club_editor", club.getId())).isZero();
        assertThat(count("club_favorite", club.getId())).isZero();
        assertThat(count("club_request", club.getId())).isZero();
        assertThat(count("club_image", club.getId())).isZero();
        assertThat(imageRepository.findById(first.getId())).isEmpty();
        verify(storage).delete(first.getStoredName());
        verify(storage).delete(second.getStoredName());

        assertThat(count("club", other.getId())).isOne();
        assertThat(count("club_favorite", other.getId())).isOne();
        assertThat(imageRepository.findById(otherPhoto.getId())).isPresent();
        verify(storage, never()).delete(otherPhoto.getStoredName());
    }

    @Test
    void 없는_동아리는_404다() {
        assertThatThrownBy(() -> deleteService.delete(999_999L))
                .isInstanceOfSatisfying(GeneralException.class, exception -> assertThat(exception.getCode())
                        .isEqualTo(ClubErrorCode.CLUB_NOT_FOUND));
    }

    private ClubImage upload() {
        return imageRepository.saveAndFlush(ClubImage.upload(ImageFormat.WEBP, 100, ClubImagePurpose.CLUB, 7L, NOW));
    }

    private static ClubRequester requester() {
        return new ClubRequester(ClubRequesterRole.PRESIDENT, "dongle@dgu.ac.kr");
    }

    private long count(String table, Long clubId) {
        String column = table.equals("club") ? "id" : "club_id";
        return ((Number) entityManager
                        .createNativeQuery("SELECT count(*) FROM " + table + " WHERE " + column + " = :id")
                        .setParameter("id", clubId)
                        .getSingleResult())
                .longValue();
    }
}
