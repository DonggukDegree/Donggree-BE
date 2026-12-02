package com.donggree.point.internal.application.readmodel;

import java.util.List;

/**
 * 관리자 회원 상세용 포인트.
 *
 * @param totalPoints     회수되지 않은 적립의 합계
 * @param recentHistories 최근 적립 내역(최신순, 회수 포함)
 */
public record AdminMemberPointsReadModel(long totalPoints, List<PointHistoryPageReadModel.Item> recentHistories) {}
