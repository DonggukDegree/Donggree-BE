package com.donggree.transcript.internal.application.query;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.transcript.CourseTrendLookupService;
import com.donggree.transcript.CourseTrendView;
import com.donggree.transcript.internal.domain.transcript.CourseTrendRow;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseTrendLookupServiceImpl implements CourseTrendLookupService {

    /** 이보다 적은 사람이 들은 과목은 누가 들었는지 짐작할 수 있어 내보내지 않는다. */
    private static final int MIN_STUDENTS = 3;

    /**
     * 개편 전후의 같은 학과로 볼 전공 과목 겹침 기준. 2026-12-22 운영 기록에서 개편된 학과는 85% 이상, 다른 학과는 77% 이하였다.
     * 기록이 적은 학과는 공통 과목 몇 개만으로 비율이 높아지므로 겹치는 과목 수도 함께 본다.
     */
    private static final int MIN_OVERLAP_PERCENT = 85;

    private static final int MIN_SHARED_COURSES = 10;

    private static final List<String> MAJOR_COURSE_TYPES = List.of("전공", "전필", "전선");
    private static final List<String> OWN_COURSE_TYPES = List.of("공교", "학기", "전공", "전필", "전선", "일교", "자선", "대기");

    private final TranscriptRepository transcriptRepository;
    private final CurriculumLookupService curriculumLookupService;

    @Override
    public List<CourseTrendView> findDepartmentTrends(
            Long memberId, Long departmentId, int sinceYear, int fromSemesterNumber) {
        return transcriptRepository
                .findCourseTrends(
                        memberId,
                        departmentId,
                        sameDepartmentIds(departmentId),
                        OWN_COURSE_TYPES,
                        sinceYear + "-1",
                        fromSemesterNumber,
                        MIN_STUDENTS)
                .stream()
                .map(CourseTrendLookupServiceImpl::toView)
                .toList();
    }

    private Set<Long> sameDepartmentIds(Long departmentId) {
        Set<Long> ids = new TreeSet<>(curriculumLookupService.findDepartmentIdsWithSameName(departmentId));
        ids.addAll(transcriptRepository.findDepartmentIdsSharingCourses(
                departmentId, MAJOR_COURSE_TYPES, MIN_SHARED_COURSES, MIN_OVERLAP_PERCENT));
        ids.add(departmentId);
        return ids;
    }

    private static CourseTrendView toView(CourseTrendRow row) {
        return new CourseTrendView(
                row.getSemesterNumber(),
                row.getCourseCode(),
                row.getCourseName(),
                row.getCourseTypeName(),
                row.getCredits());
    }
}
