package com.donggree.commute.internal.presentation.dto;

import com.donggree.commute.internal.application.readmodel.EscalatorReadModel;
import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.domain.EscalatorStatus;
import java.time.LocalDateTime;
import java.util.List;

/** 등굣길 에스컬레이터 상태. 제보한 회원은 수만 보낸다. */
public record EscalatorListResponse(List<Item> escalators) {

    public static EscalatorListResponse from(List<EscalatorReadModel> escalators) {
        return new EscalatorListResponse(escalators.stream().map(Item::from).toList());
    }

    /**
     * @param stopped  멈췄으면 true, 운행 중이면 false, 알 수 없으면 null
     * @param source   REPORT(회원 제보), OFFICIAL(서울교통공사), NONE(정보 없음)
     * @param myReport 내가 최근에 알려준 상태. 없으면 null
     */
    public record Item(
            Escalator id,
            String station,
            int exit,
            Boolean stopped,
            EscalatorStatus.Source source,
            int stoppedCount,
            int runningCount,
            LocalDateTime updatedAt,
            Boolean myReport) {

        private static Item from(EscalatorReadModel item) {
            EscalatorStatus status = item.status();
            return new Item(
                    item.escalator(),
                    item.escalator().getStation(),
                    item.escalator().getExit(),
                    status.stopped(),
                    status.source(),
                    status.stoppedCount(),
                    status.runningCount(),
                    status.updatedAt(),
                    item.myReport());
        }
    }
}
