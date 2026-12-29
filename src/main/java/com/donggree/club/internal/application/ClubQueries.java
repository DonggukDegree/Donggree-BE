package com.donggree.club.internal.application;

import com.donggree.club.internal.application.readmodel.ClubListRow;
import java.util.List;
import java.util.Map;

/** 동아리 읽기 모델을 반환하는 응용 계층 조회 계약. */
public interface ClubQueries {

    /** 모든 동아리(숨긴 동아리 포함, hidden으로 구분)의 목록 계산용 값과 가장 최근 모집 건(ID순). */
    List<ClubListRow> findListRows();

    /** 찜 많은 순으로 조회할 때만 전체 회원의 찜 수를 동아리별로 집계한다. */
    Map<Long, Long> findFavoriteCounts();
}
