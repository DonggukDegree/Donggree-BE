package com.donggree.roadmap.internal.application;

import com.donggree.roadmap.internal.application.readmodel.RoadmapReadModel;
import com.donggree.roadmap.internal.domain.Roadmap;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import com.donggree.roadmap.internal.domain.RoadmapRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoadmapQueryService {

    private final RoadmapRepository roadmapRepository;
    private final RoadmapEvaluator evaluator;

    /** 저장한 계획이 없으면 빈 계획으로 남은 요건만 돌려준다. */
    public RoadmapReadModel getRoadmap(Long memberId) {
        RoadmapPlan plan =
                roadmapRepository.findById(memberId).map(Roadmap::getPlan).orElseGet(RoadmapPlan::empty);
        return evaluator.evaluate(memberId, plan);
    }
}
