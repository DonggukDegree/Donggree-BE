package com.donggree.commute.internal.application;

import com.donggree.commute.internal.domain.Escalator;
import java.util.Map;
import java.util.Optional;

/** 서울교통공사 승강기 가동현황 조회. */
public interface OfficialEscalatorClient {

    /**
     * 에스컬레이터별로 멈췄는지 조회한다. 데이터에 없는 곳은 결과에 넣지 않는다.
     *
     * @return 인증키가 없거나 조회에 실패하면 빈 값
     */
    Optional<Map<Escalator, Boolean>> fetchStopped();
}
