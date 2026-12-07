package com.donggree.club.internal.application.admin;

import com.donggree.club.internal.application.ClubImageStorage;
import com.donggree.club.internal.application.exception.ClubErrorCode;
import com.donggree.club.internal.domain.Club;
import com.donggree.club.internal.domain.ClubImage;
import com.donggree.club.internal.domain.ClubImageRepository;
import com.donggree.club.internal.domain.ClubRepository;
import com.donggree.global.apiPayload.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 관리자 동아리 삭제(Command) 응용 서비스. 되돌릴 수 없다.
 *
 * <p>사진 행(동아리 FK에 연쇄 삭제가 없음)을 먼저 지운 뒤 동아리를 지우고, 분야·모집·요청·직접 수정 권한·찜은 DB 연쇄 삭제로 함께
 * 지운다. 사진 파일은 커밋 뒤에 지운다. 파일 삭제에 실패해도 남는 것은 참조 없는 파일뿐이다. 적립 내역은 건드리지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminClubDeleteService {

    private final ClubRepository clubRepository;
    private final ClubImageRepository imageRepository;
    private final ClubImageStorage storage;
    private final TransactionTemplate transactionTemplate;

    public void delete(Long clubId) {
        List<String> storedNames = transactionTemplate.execute(status -> {
            Club club = clubRepository
                    .findById(clubId)
                    .orElseThrow(() -> new GeneralException(ClubErrorCode.CLUB_NOT_FOUND));
            List<ClubImage> images = imageRepository.findByClubIdOrderBySortOrderAsc(clubId);
            imageRepository.deleteAll(images);
            imageRepository.flush();
            clubRepository.delete(club);
            clubRepository.flush();
            return images.stream().map(ClubImage::getStoredName).toList();
        });
        if (storedNames != null) deleteFiles(storedNames);
    }

    private void deleteFiles(List<String> storedNames) {
        for (String storedName : storedNames) {
            try {
                storage.delete(storedName);
            } catch (RuntimeException exception) {
                log.warn("삭제한 동아리 사진 파일을 지우지 못함 storedName={}", storedName, exception);
            }
        }
    }
}
