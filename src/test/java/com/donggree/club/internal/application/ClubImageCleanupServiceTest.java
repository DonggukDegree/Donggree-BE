package com.donggree.club.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.donggree.club.internal.domain.ClubImage;
import com.donggree.club.internal.domain.ClubImageRepository;
import com.donggree.club.internal.domain.ImageFormat;
import com.donggree.club.internal.domain.enums.ClubImagePurpose;
import com.donggree.global.storage.ImageStorage;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class ClubImageCleanupServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 4, 10);

    private final ClubImageRepository repository = mock(ClubImageRepository.class);
    private final ImageStorage storage = mock(ImageStorage.class);
    private final TransactionTemplate transactionTemplate = mock(TransactionTemplate.class);
    private final ClubImageCleanupService service =
            new ClubImageCleanupService(repository, storage, () -> NOW, transactionTemplate);

    @Test
    @SuppressWarnings("unchecked")
    void 연결_안_된_동아리_사진과_쓰이지_않는_배너_사진을_행부터_지우고_파일을_지운다() {
        ClubImage club = ClubImage.upload(ImageFormat.WEBP, 10, ClubImagePurpose.CLUB, 7L, NOW.minusDays(40));
        ClubImage banner = ClubImage.upload(ImageFormat.WEBP, 10, ClubImagePurpose.BANNER, 7L, NOW.minusDays(40));
        given(repository.findExpiredUnattached(NOW.minusDays(30))).willReturn(List.of(club));
        given(repository.findExpiredUnusedBanners(NOW.minusDays(30))).willReturn(List.of(banner));
        given(transactionTemplate.execute(org.mockito.ArgumentMatchers.any()))
                .willAnswer(
                        invocation -> ((TransactionCallback<Object>) invocation.getArgument(0)).doInTransaction(null));

        assertThat(service.deleteExpired()).isEqualTo(2);

        verify(repository).deleteAll(anyList());
        verify(storage).delete(club.getStoredName());
        verify(storage).delete(banner.getStoredName());
        assertThat(banner.getStoredName()).startsWith("club/banners/");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 파일_한_장_삭제에_실패해도_나머지_파일을_지운다() {
        ClubImage first = ClubImage.upload(ImageFormat.WEBP, 10, ClubImagePurpose.CLUB, 7L, NOW.minusDays(40));
        ClubImage second = ClubImage.upload(ImageFormat.WEBP, 10, ClubImagePurpose.CLUB, 7L, NOW.minusDays(40));
        given(repository.findExpiredUnattached(NOW.minusDays(30))).willReturn(List.of(first, second));
        given(transactionTemplate.execute(org.mockito.ArgumentMatchers.any()))
                .willAnswer(
                        invocation -> ((TransactionCallback<Object>) invocation.getArgument(0)).doInTransaction(null));
        org.mockito.BDDMockito.willThrow(new IllegalStateException("저장소 장애"))
                .given(storage)
                .delete(first.getStoredName());

        assertThat(service.deleteExpired()).isEqualTo(2);

        verify(storage).delete(second.getStoredName());
    }
}
