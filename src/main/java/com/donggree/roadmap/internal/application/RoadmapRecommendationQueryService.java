package com.donggree.roadmap.internal.application;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.graduation.PlannedGraduationService;
import com.donggree.graduation.PlannedGraduationService.CourseCandidate;
import com.donggree.graduation.RequirementKey;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations.Course;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations.Semester;
import com.donggree.transcript.CourseTrendLookupService;
import com.donggree.transcript.CourseTrendView;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.transcript.TranscriptView;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 같은 학과 학생들이 같은 순서의 학기에 많이 들은 과목 중 회원이 아직 이수하지 않은 과목을 고른다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoadmapRecommendationQueryService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final int RECENT_YEARS = 4;
    /** 편입생은 3학년으로 들어온다. 성적표의 등록 학기 수에는 그 전 학기가 없다. */
    private static final int SEMESTERS_BEFORE_TRANSFER = 4;

    private static final int MAX_COURSES_PER_SEMESTER = 10;

    private final TranscriptLookupService transcriptLookupService;
    private final CourseTrendLookupService courseTrendLookupService;
    private final PlannedGraduationService plannedGraduationService;
    private final CurriculumLookupService curriculumLookupService;
    private final RoadmapStudents students;

    /** 성적표가 있으면 다음 학기부터, 학과를 고른 신입생이면 첫 학기부터 찾는다. 둘 다 아니면 추천도 없다. */
    public RoadmapRecommendations getRecommendations(Long memberId) {
        TranscriptView transcript =
                transcriptLookupService.findByMemberId(memberId).orElse(null);
        if (transcript == null) {
            return students.findFreshmanYear(memberId)
                    .flatMap(year -> students.findSelected(memberId, year))
                    .map(student -> recommend(
                            memberId,
                            student.departmentId(),
                            1,
                            Set.of(),
                            candidates -> plannedGraduationService.findRequirementKeys(student, candidates)))
                    .orElseGet(() -> new RoadmapRecommendations(null, 1, List.of()));
        }
        if (transcript.departmentId() == null) return new RoadmapRecommendations(null, 1, List.of());
        Long departmentId = transcript.departmentId();
        int next = 1
                + transcriptLookupService
                        .findCompletedSemestersByMemberId(memberId)
                        .orElse(0)
                + (transcript.transfer() ? SEMESTERS_BEFORE_TRANSFER : 0);
        Set<String> completedNames = transcript.courseRecords().stream()
                .filter(record -> record.passed() && record.courseName() != null)
                .map(record -> normalizeName(record.courseName()))
                .collect(Collectors.toSet());
        return recommend(
                memberId,
                departmentId,
                next,
                completedNames,
                candidates -> plannedGraduationService.findRequirementKeys(memberId, candidates));
    }

    private RoadmapRecommendations recommend(
            Long memberId,
            Long departmentId,
            int next,
            Set<String> completedNames,
            Function<List<CourseCandidate>, Map<String, String>> requirementKeyFinder) {
        int sinceYear = LocalDate.now(KOREA).getYear() - RECENT_YEARS + 1;

        List<CourseTrendView> trends =
                courseTrendLookupService.findDepartmentTrends(memberId, departmentId, sinceYear, next);
        List<CourseCandidate> candidates = trends.stream()
                .map(trend -> new CourseCandidate(trend.courseCode(), trend.courseTypeName()))
                .distinct()
                .toList();
        Map<String, String> requirementKeys = candidates.isEmpty() ? Map.of() : requirementKeyFinder.apply(candidates);
        List<Semester> semesters = trends.stream()
                .collect(Collectors.groupingBy(CourseTrendView::semesterNumber, TreeMap::new, Collectors.toList()))
                .entrySet()
                .stream()
                .map(entry -> new Semester(entry.getKey(), courses(entry.getValue(), requirementKeys, completedNames)))
                .toList();
        return new RoadmapRecommendations(
                curriculumLookupService
                        .findDepartmentNamesByIds(List.of(departmentId))
                        .get(departmentId),
                next,
                semesters);
    }

    /** 학과 개편으로 학수번호가 바뀐 과목도 이미 들은 과목으로 알아보도록 이름으로 비교한다. */
    private static String normalizeName(String courseName) {
        return courseName.replace("<영어>", "").replaceAll("\\s", "");
    }

    /** 동일유사 학수번호는 같은 필수 요건에 이어지므로 가장 많이 들은 번호 하나만 남긴다. */
    private static List<Course> courses(
            List<CourseTrendView> trends, Map<String, String> requirementKeys, Set<String> completedNames) {
        List<Course> result = new ArrayList<>();
        Set<String> required = new HashSet<>();
        for (CourseTrendView trend : trends) {
            String key = requirementKeys.get(trend.courseCode());
            if (key == null || result.size() == MAX_COURSES_PER_SEMESTER) continue;
            if (completedNames.contains(normalizeName(trend.courseName()))) continue;
            if (RequirementKey.parse(key).kind() == RequirementKey.Kind.REQUIRED && !required.add(key)) continue;
            result.add(new Course(trend.courseCode(), trend.courseName(), trend.credits(), key));
        }
        return List.copyOf(result);
    }
}
