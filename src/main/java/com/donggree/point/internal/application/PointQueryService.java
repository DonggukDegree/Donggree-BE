package com.donggree.point.internal.application;

import com.donggree.point.internal.application.readmodel.AdminMemberPointsReadModel;
import com.donggree.point.internal.application.readmodel.PointHistoryPageReadModel;
import com.donggree.point.internal.domain.PointHistory;
import com.donggree.point.internal.domain.PointHistoryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PointQueryService {

    static final int PAGE_SIZE = 20;
    static final int ADMIN_RECENT_SIZE = 10;

    private final PointHistoryRepository historyRepository;

    /** 회수되지 않은 적립의 합계. */
    public long getTotalPoints(Long memberId) {
        return historyRepository.sumActiveAmount(memberId);
    }

    /**
     * 내 적립 내역을 최신순으로 {@value #PAGE_SIZE}개씩 반환한다. 회수된 적립도 표시용으로 포함한다.
     *
     * @param cursor 이전 페이지의 nextCursor. 첫 페이지는 null
     */
    public PointHistoryPageReadModel getHistories(Long memberId, Long cursor) {
        Limit limit = Limit.of(PAGE_SIZE + 1);
        List<PointHistory> fetched = cursor == null
                ? historyRepository.findByMemberIdOrderByIdDesc(memberId, limit)
                : historyRepository.findByMemberIdAndIdLessThanOrderByIdDesc(memberId, cursor, limit);
        boolean hasNext = fetched.size() > PAGE_SIZE;
        List<PointHistory> page = hasNext ? fetched.subList(0, PAGE_SIZE) : fetched;
        List<PointHistoryPageReadModel.Item> items =
                page.stream().map(PointQueryService::toItem).toList();
        return new PointHistoryPageReadModel(items, hasNext ? page.getLast().getId() : null);
    }

    /**
     * 관리자 회원 상세용 포인트. 총 포인트(회수 제외)와 최근 적립 내역 최신순 {@value #ADMIN_RECENT_SIZE}개(회수 포함).
     * 회원 존재는 확인하지 않으며, 내역이 없으면 0과 빈 목록이다.
     */
    public AdminMemberPointsReadModel getAdminMemberPoints(Long memberId) {
        return new AdminMemberPointsReadModel(
                getTotalPoints(memberId),
                historyRepository.findByMemberIdOrderByIdDesc(memberId, Limit.of(ADMIN_RECENT_SIZE)).stream()
                        .map(PointQueryService::toItem)
                        .toList());
    }

    private static PointHistoryPageReadModel.Item toItem(PointHistory history) {
        return new PointHistoryPageReadModel.Item(
                history.getId(), history.getReason(), history.getAmount(), history.isRevoked(), history.getCreatedAt());
    }
}
