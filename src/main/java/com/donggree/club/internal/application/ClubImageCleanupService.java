package com.donggree.club.internal.application;

import com.donggree.club.internal.domain.ClubImage;
import com.donggree.club.internal.domain.ClubImageRepository;
import com.donggree.global.logging.RequestDiagnostics;
import com.donggree.global.storage.ImageStorage;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 30일이 지난 쓰이지 않는 사진을 지운다: 동아리에 연결되지 않았고 검토 중 요청에도 없는 동아리 사진, 어느 배너에도 쓰이지 않는 배너 사진
 * (교체·삭제된 배너의 이전 사진, 저장하지 않고 나간 업로드).
 * 행을 먼저 지우고 커밋한 뒤 파일을 지운다. 파일 삭제에 실패해도 남는 것은 참조 없는 파일뿐이다.
 * 한 장의 삭제 실패가 나머지 정리를 막지 않도록 끝까지 진행하고, 실패는 건수와 첫 원인을 백그라운드 실패 로그로 남긴다.
 */
@Service
@RequiredArgsConstructor
public class ClubImageCleanupService {

    static final int RETENTION_DAYS = 30;

    private final ClubImageRepository imageRepository;
    private final ImageStorage storage;
    private final ClubClock clock;
    private final TransactionTemplate transactionTemplate;

    /** @return 지운 사진 수 */
    public int deleteExpired() {
        List<String> names = transactionTemplate.execute(status -> {
            LocalDateTime before = clock.now().minusDays(RETENTION_DAYS);
            List<ClubImage> expired = new ArrayList<>(imageRepository.findExpiredUnattached(before));
            expired.addAll(imageRepository.findExpiredUnusedBanners(before));
            imageRepository.deleteAll(expired);
            return expired.stream().map(ClubImage::getStoredName).toList();
        });
        if (names == null) return 0;
        int failed = 0;
        RuntimeException firstFailure = null;
        for (String name : names) {
            try {
                storage.delete(name);
            } catch (RuntimeException exception) {
                failed++;
                if (firstFailure == null) firstFailure = exception;
            }
        }
        if (firstFailure != null) {
            RequestDiagnostics.backgroundFailure("club_image_cleanup_delete", firstFailure, failed, names.size());
        }
        return names.size();
    }
}
