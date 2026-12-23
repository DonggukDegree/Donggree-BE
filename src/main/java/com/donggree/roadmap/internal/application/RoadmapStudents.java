package com.donggree.roadmap.internal.application;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.graduation.NewStudent;
import com.donggree.roadmap.internal.application.exception.RoadmapErrorCode;
import com.donggree.roadmap.internal.domain.RoadmapRepository;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.user.UserLookupService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 성적표 없이 로드맵을 쓰는 신입생을 가려내고, 고른 학과를 판정 입력으로 바꾼다. */
@Component
@RequiredArgsConstructor
class RoadmapStudents {

    /** 신입생 로드맵을 처음 여는 학번. 그 전 학번은 성적표를 발급받을 수 있다. */
    private static final int FIRST_ADMISSION_YEAR = 2027;

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final TranscriptLookupService transcriptLookupService;
    private final UserLookupService userLookupService;
    private final CurriculumLookupService curriculumLookupService;
    private final RoadmapRepository roadmapRepository;

    /** 성적표가 없는 신입생이면 입학년도. 그 밖의 학생은 비어 있다. */
    Optional<Integer> findFreshmanYear(Long memberId) {
        if (transcriptLookupService.findCompletedSemestersByMemberId(memberId).isPresent()) return Optional.empty();
        int thisYear = LocalDate.now(KOREA).getYear();
        return userLookupService.findAdmissionYear(memberId).filter(year -> isFreshman(year, thisYear));
    }

    /** 올해 입학했거나, 합격한 뒤 입학을 앞둔 학번이다. */
    static boolean isFreshman(int admissionYear, int thisYear) {
        return admissionYear >= Math.max(FIRST_ADMISSION_YEAR, thisYear) && admissionYear <= thisYear + 1;
    }

    /** 신입생이 고른 학과. 아직 고르지 않았으면 404(ROADMAP404_1)로 화면이 학과 선택을 먼저 띄우게 한다. */
    NewStudent requireDepartment(Long memberId, int admissionYear) {
        return findSelected(memberId, admissionYear)
                .orElseThrow(() -> new GeneralException(RoadmapErrorCode.DEPARTMENT_REQUIRED));
    }

    /** 학번을 고쳤거나 졸업 요건이 바뀌어 더는 고를 수 없는 학과나 과정이면, 다시 고를 수 있도록 고르지 않은 것으로 본다. */
    Optional<NewStudent> findSelected(Long memberId, int admissionYear) {
        return roadmapRepository
                .findById(memberId)
                .filter(roadmap -> findDepartments(admissionYear).stream()
                        .anyMatch(department -> department.id().equals(roadmap.getDepartmentId())
                                && department.offers(roadmap.getDepartmentTrack())))
                .map(roadmap -> new NewStudent(admissionYear, roadmap.getDepartmentId(), roadmap.getDepartmentTrack()));
    }

    /** 입학년도에 적용할 졸업 요건이 있는 학과와 고를 수 있는 과정. */
    List<DepartmentView> findDepartments(int admissionYear) {
        return curriculumLookupService.findDepartmentsWithRequirementSet(admissionYear);
    }
}
