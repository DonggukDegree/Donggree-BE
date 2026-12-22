package com.donggree.roadmap.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.graduation.NewStudent;
import com.donggree.graduation.PlannedGraduationService;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations.Course;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations.Semester;
import com.donggree.roadmap.internal.domain.Roadmap;
import com.donggree.roadmap.internal.domain.RoadmapRepository;
import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.CourseTrendLookupService;
import com.donggree.transcript.CourseTrendView;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.transcript.TranscriptView;
import com.donggree.user.UserLookupService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RoadmapRecommendationQueryServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long DEPARTMENT_ID = 100L;
    private static final String MAJOR = "free:FIRST_MAJOR";
    private static final String REQUIRED = "required:FIRST_MAJOR:CSC4018";

    private final TranscriptLookupService transcripts = mock(TranscriptLookupService.class);
    private final CourseTrendLookupService trends = mock(CourseTrendLookupService.class);
    private final PlannedGraduationService graduation = mock(PlannedGraduationService.class);
    private final CurriculumLookupService curriculum = mock(CurriculumLookupService.class);
    private final UserLookupService users = mock(UserLookupService.class);
    private final RoadmapRepository roadmaps = mock(RoadmapRepository.class);
    private final RoadmapRecommendationQueryService service = new RoadmapRecommendationQueryService(
            transcripts, trends, graduation, curriculum, new RoadmapStudents(transcripts, users, curriculum, roadmaps));

    @Test
    void 이수한_과목과_같은_필수_과목의_다른_번호를_빼고_학기별로_묶는다() {
        student(6, false);
        departmentTrends(
                7,
                trend(7, "CSC4001"),
                trend(7, "CSC4018"),
                trend(7, "CSE4066"),
                trend(7, "CSC0000"),
                trend(8, "CSC4002"));
        keys(Map.of("CSC4001", MAJOR, "CSC4018", REQUIRED, "CSE4066", REQUIRED, "CSC4002", MAJOR));

        RoadmapRecommendations result = service.getRecommendations(MEMBER_ID);

        assertThat(result.departmentName()).isEqualTo("컴퓨터공학전공");
        assertThat(result.nextSemesterNumber()).isEqualTo(7);
        assertThat(result.semesters())
                .containsExactly(
                        new Semester(7, List.of(course("CSC4001", MAJOR), course("CSC4018", REQUIRED))),
                        new Semester(8, List.of(course("CSC4002", MAJOR))));
    }

    @Test
    void 기록이_모자란_학기는_빼고_모두_이수한_학기는_빈_목록으로_구분한다() {
        student(5, false);
        departmentTrends(6, trend(6, "CSC4001"), trend(8, "CSC4002"));
        keys(Map.of("CSC4002", MAJOR));

        assertThat(service.getRecommendations(MEMBER_ID).semesters())
                .containsExactly(new Semester(6, List.of()), new Semester(8, List.of(course("CSC4002", MAJOR))));
    }

    @Test
    void 학수번호가_바뀌었어도_이름이_같은_과목을_이수했으면_뺀다() {
        TranscriptView transcript = student(6, false);
        given(transcript.courseRecords())
                .willReturn(List.of(
                        new CourseRecordView("2024-1", "CSE4001", "전공", null, "과목CSC4001<영어>", 3, true, false),
                        new CourseRecordView("2024-1", "CSE4002", "전공", null, "과목 CSC4002", 3, false, false)));
        departmentTrends(7, trend(7, "CSC4001"), trend(7, "CSC4002"));
        keys(Map.of("CSC4001", MAJOR, "CSC4002", MAJOR));

        assertThat(service.getRecommendations(MEMBER_ID).semesters())
                .containsExactly(new Semester(7, List.of(course("CSC4002", MAJOR))));
    }

    @Test
    void 편입생은_3학년부터_센_학기로_찾고_기록이_없어도_학과명은_준다() {
        student(1, true);
        departmentTrends(6);

        RoadmapRecommendations result = service.getRecommendations(MEMBER_ID);

        assertThat(result.nextSemesterNumber()).isEqualTo(6);
        assertThat(result.departmentName()).isEqualTo("컴퓨터공학전공");
        assertThat(result.semesters()).isEmpty();
        verify(trends).findDepartmentTrends(MEMBER_ID, DEPARTMENT_ID, sinceYear(), 6);
        verifyNoInteractions(graduation);
    }

    @Test
    void 한_학기에_많이_들은_순으로_10과목까지만_준다() {
        student(7, false);
        CourseTrendView[] many = IntStream.range(0, 12)
                .mapToObj(i -> trend(8, "CSC40" + (10 + i)))
                .toArray(CourseTrendView[]::new);
        departmentTrends(8, many);
        keys(Arrays.stream(many).collect(Collectors.toMap(CourseTrendView::courseCode, trend -> MAJOR)));

        List<Course> courses =
                service.getRecommendations(MEMBER_ID).semesters().getFirst().courses();

        assertThat(courses).hasSize(10);
        assertThat(courses.getFirst().courseCode()).isEqualTo("CSC4010");
    }

    @Test
    void 성적표가_없으면_빈_추천이다() {
        given(transcripts.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThat(service.getRecommendations(MEMBER_ID).semesters()).isEmpty();
        verifyNoInteractions(trends, graduation);
    }

    @Test
    void 학과를_고른_신입생은_첫_학기부터_추천한다() {
        int nextYear = LocalDate.now(ZoneId.of("Asia/Seoul")).getYear() + 1;
        NewStudent student = new NewStudent(nextYear, DEPARTMENT_ID);
        Roadmap roadmap = mock(Roadmap.class);
        given(roadmap.getDepartmentId()).willReturn(DEPARTMENT_ID);
        given(users.findAdmissionYear(MEMBER_ID)).willReturn(Optional.of(nextYear));
        given(roadmaps.findById(MEMBER_ID)).willReturn(Optional.of(roadmap));
        given(curriculum.findDepartmentNamesByIds(List.of(DEPARTMENT_ID))).willReturn(Map.of(DEPARTMENT_ID, "컴퓨터공학전공"));
        given(curriculum.findDepartmentsWithRequirementSet(nextYear, false))
                .willReturn(List.of(new DepartmentView(DEPARTMENT_ID, "AI융합대학", "컴퓨터공학전공")));
        departmentTrends(1, trend(1, "CSC4001"));
        given(graduation.findRequirementKeys(eq(student), anyList())).willReturn(Map.of("CSC4001", MAJOR));

        RoadmapRecommendations result = service.getRecommendations(MEMBER_ID);

        assertThat(result.nextSemesterNumber()).isEqualTo(1);
        assertThat(result.semesters()).containsExactly(new Semester(1, List.of(course("CSC4001", MAJOR))));
    }

    private TranscriptView student(int completedSemesters, boolean transfer) {
        TranscriptView transcript = mock(TranscriptView.class);
        given(transcript.departmentId()).willReturn(DEPARTMENT_ID);
        given(transcript.transfer()).willReturn(transfer);
        given(transcripts.findByMemberId(MEMBER_ID)).willReturn(Optional.of(transcript));
        given(transcripts.findCompletedSemestersByMemberId(MEMBER_ID)).willReturn(Optional.of(completedSemesters));
        given(curriculum.findDepartmentNamesByIds(List.of(DEPARTMENT_ID))).willReturn(Map.of(DEPARTMENT_ID, "컴퓨터공학전공"));
        return transcript;
    }

    private void departmentTrends(int from, CourseTrendView... rows) {
        given(trends.findDepartmentTrends(MEMBER_ID, DEPARTMENT_ID, sinceYear(), from))
                .willReturn(List.of(rows));
    }

    private void keys(Map<String, String> keys) {
        given(graduation.findRequirementKeys(eq(MEMBER_ID), anyList())).willReturn(keys);
    }

    private static int sinceYear() {
        return LocalDate.now(ZoneId.of("Asia/Seoul")).getYear() - 3;
    }

    private static CourseTrendView trend(int number, String code) {
        return new CourseTrendView(number, code, "과목 " + code, "전공", 3);
    }

    private static Course course(String code, String key) {
        return new Course(code, "과목 " + code, 3, key);
    }
}
