package com.donggree.roadmap.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.roadmap.internal.application.exception.RoadmapErrorCode;
import com.donggree.roadmap.internal.application.readmodel.FreshmanDepartments;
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
    private final RoadmapStudents students;

    /** 저장한 계획이 없으면 빈 계획으로 남은 요건만 돌려준다. */
    public RoadmapReadModel getRoadmap(Long memberId) {
        RoadmapPlan plan =
                roadmapRepository.findById(memberId).map(Roadmap::getPlan).orElseGet(RoadmapPlan::empty);
        return evaluator.evaluate(memberId, plan);
    }

    /** 성적표가 없는 신입생이 고를 수 있는 학과. 그 밖의 학생은 409(ROADMAP409_1)다. */
    public FreshmanDepartments getFreshmanDepartments(Long memberId) {
        int admissionYear = students.findFreshmanYear(memberId)
                .orElseThrow(() -> new GeneralException(RoadmapErrorCode.FRESHMAN_ONLY));
        return new FreshmanDepartments(admissionYear, students.findDepartments(admissionYear));
    }
}
