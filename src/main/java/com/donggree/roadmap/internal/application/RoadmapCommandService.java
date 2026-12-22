package com.donggree.roadmap.internal.application;

import com.donggree.roadmap.internal.application.readmodel.RoadmapReadModel;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import com.donggree.roadmap.internal.domain.RoadmapRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class RoadmapCommandService {

    private final RoadmapRepository roadmapRepository;
    private final RoadmapEvaluator evaluator;

    /** 계획 전체를 바꾸고 새 판정 결과를 돌려준다. 성적표가 없거나 요건 키가 잘못되면 저장하지 않는다. */
    public RoadmapReadModel save(Long memberId, RoadmapPlan plan) {
        RoadmapReadModel result = evaluator.evaluate(memberId, plan);
        roadmapRepository.createIfAbsent(memberId);
        roadmapRepository.findById(memberId).orElseThrow().replacePlan(plan);
        return result;
    }
}
