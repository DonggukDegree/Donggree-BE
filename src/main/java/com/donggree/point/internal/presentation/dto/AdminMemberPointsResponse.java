package com.donggree.point.internal.presentation.dto;

import com.donggree.point.internal.application.readmodel.AdminMemberPointsReadModel;
import java.util.List;

/** 관리자 회원 상세용 포인트. 총 포인트(회수 제외)와 최근 적립 내역 최신순 10개(회수 포함, 내 적립 내역과 같은 모양). */
public record AdminMemberPointsResponse(long totalPoints, List<PointHistoryPageResponse.History> recentHistories) {

    public static AdminMemberPointsResponse from(AdminMemberPointsReadModel points) {
        return new AdminMemberPointsResponse(
                points.totalPoints(),
                points.recentHistories().stream()
                        .map(PointHistoryPageResponse.History::from)
                        .toList());
    }
}
