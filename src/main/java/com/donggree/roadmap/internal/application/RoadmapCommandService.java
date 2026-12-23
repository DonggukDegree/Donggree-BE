package com.donggree.roadmap.internal.application;

import com.donggree.curriculum.StudentTrack;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.roadmap.internal.application.exception.RoadmapErrorCode;
import com.donggree.roadmap.internal.application.readmodel.RoadmapReadModel;
import com.donggree.roadmap.internal.domain.Roadmap;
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
    private final RoadmapStudents students;

    /** 계획 전체를 바꾸고 새 판정 결과를 돌려준다. 성적표가 없거나 요건 키가 잘못되면 저장하지 않는다. */
    public RoadmapReadModel save(Long memberId, RoadmapPlan plan) {
        RoadmapReadModel result = evaluator.evaluate(memberId, plan);
        roadmapRepository.createIfAbsent(memberId);
        roadmapRepository.findById(memberId).orElseThrow().replacePlan(plan);
        return result;
    }

    /** 성적표가 없는 신입생의 학과와 과정을 고르거나 바꾼다. 바꾸면 담은 과목을 모두 비우고 새 학과의 졸업 요건을 돌려준다. */
    public RoadmapReadModel changeDepartment(Long memberId, Long departmentId, StudentTrack track) {
        int admissionYear = students.findFreshmanYear(memberId)
                .orElseThrow(() -> new GeneralException(RoadmapErrorCode.FRESHMAN_ONLY));
        if (students.findDepartments(admissionYear).stream()
                .noneMatch(department -> department.id().equals(departmentId) && department.offers(track))) {
            throw new GeneralException(RoadmapErrorCode.DEPARTMENT_NOT_AVAILABLE);
        }
        roadmapRepository.createIfAbsent(memberId);
        Roadmap roadmap = roadmapRepository.findById(memberId).orElseThrow();
        roadmap.changeDepartment(departmentId, track);
        return evaluator.evaluate(memberId, roadmap.getPlan());
    }
}
