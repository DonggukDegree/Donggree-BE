package com.donggree.roadmap.internal.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.curriculum.DepartmentView;
import com.donggree.curriculum.StudentTrack;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.graduation.RequirementKey;
import com.donggree.roadmap.internal.application.RoadmapCommandService;
import com.donggree.roadmap.internal.application.RoadmapQueryService;
import com.donggree.roadmap.internal.application.RoadmapRecommendationQueryService;
import com.donggree.roadmap.internal.application.readmodel.FreshmanDepartments;
import com.donggree.roadmap.internal.application.readmodel.RoadmapReadModel;
import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import com.donggree.user.UserLookupService;
import com.donggree.user.internal.application.exception.UserErrorCode;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class RoadmapControllerTest extends RestDocsSupport {

    private static final Long MEMBER_ID = 1L;
    private static final String BODY =
            """
            {"semesters":[{"id":"2027-1","goal":18,"goalOrder":1,"added":false}],
             "courses":[{"id":"a1","requirementKey":"free:FIRST_MAJOR","semester":"2027-1","name":"자료구조",
                         "courseCode":"CSE2017","alternative":"이산수학","credits":3,"english":true}],
             "checkedKeys":["rule:5"]}
            """;

    private final RoadmapQueryService queryService = mock(RoadmapQueryService.class);
    private final RoadmapCommandService commandService = mock(RoadmapCommandService.class);
    private final RoadmapRecommendationQueryService recommendationQueryService =
            mock(RoadmapRecommendationQueryService.class);
    private final UserLookupService userLookupService = mock(UserLookupService.class);

    @Override
    protected Object initController() {
        return new RoadmapController(queryService, commandService, recommendationQueryService, userLookupService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @BeforeEach
    void login() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(MEMBER_ID, null, Collections.emptyList()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 로드맵을_조회한다() throws Exception {
        given(queryService.getRoadmap(MEMBER_ID)).willReturn(result());

        mockMvc.perform(get("/api/roadmap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.groups[0].items[0].kind").value("REQUIRED"))
                .andDo(document("roadmap-get", responseFields(responses())));
    }

    @Test
    void 로드맵을_저장한다() throws Exception {
        given(commandService.save(eq(MEMBER_ID), any())).willReturn(result());

        mockMvc.perform(put("/api/roadmap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andDo(document("roadmap-save", requestFields(plan("")), responseFields(responses())));

        verify(commandService).save(MEMBER_ID, plan());
    }

    @Test
    void 값이_잘못되면_400이고_저장하지_않는다() throws Exception {
        for (String body : List.of(
                BODY.replace("\"credits\":3", "\"credits\":9"),
                BODY.replace("\"goal\":18", "\"goal\":25"),
                BODY.replace("CSE2017", "<script>"))) {
            mockMvc.perform(put("/api/roadmap")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("ROADMAP400_1"));
        }
        mockMvc.perform(put("/api/roadmap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesters\":[null],\"courses\":[],\"checkedKeys\":[]}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(commandService);
    }

    @Test
    void 동국대_학생이_아니면_403이다() throws Exception {
        doThrow(new GeneralException(UserErrorCode.DONGGUK_STUDENT_ONLY))
                .when(userLookupService)
                .requireDonggukStudent(MEMBER_ID);

        mockMvc.perform(get("/api/roadmap")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/roadmap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER403_2"));
        mockMvc.perform(get("/api/roadmap/recommendations")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/roadmap/departments")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/roadmap/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":100}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(queryService, commandService, recommendationQueryService);
    }

    @Test
    void 신입생이_고를_수_있는_학과를_조회한다() throws Exception {
        given(queryService.getFreshmanDepartments(MEMBER_ID))
                .willReturn(new FreshmanDepartments(
                        2027,
                        List.of(new DepartmentView(
                                100L, "첨단융합대학", "컴퓨터·AI학부", List.of(StudentTrack.ADVANCED, StudentTrack.GENERAL)))));

        mockMvc.perform(get("/api/roadmap/departments"))
                .andExpect(status().isOk())
                .andDo(document(
                        "roadmap-departments",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.admissionYear").description("입학년도"),
                                fieldWithPath("result.departments[].id").description("학과 ID"),
                                fieldWithPath("result.departments[].collegeName")
                                        .description("단과대학명"),
                                fieldWithPath("result.departments[].tracks")
                                        .description("골라야 하는 과정 (ADVANCED: 심화과정, GENERAL: 일반과정, 나누지 않는 학과면 빈 배열)"),
                                fieldWithPath("result.departments[].departmentName")
                                        .description("학과명"))));
    }

    @Test
    void 신입생의_학과를_바꾼다() throws Exception {
        given(commandService.changeDepartment(MEMBER_ID, 100L, StudentTrack.ADVANCED))
                .willReturn(result());

        mockMvc.perform(put("/api/roadmap/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":100,\"track\":\"ADVANCED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.freshman.departmentName").value("컴퓨터·AI학부"))
                .andDo(document(
                        "roadmap-change-department",
                        requestFields(
                                fieldWithPath("departmentId").description("고른 학과 ID"),
                                fieldWithPath("track")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("고른 과정 (ADVANCED: 심화과정, GENERAL: 일반과정, 과정을 나누지 않는 학과면 null)"))));

        mockMvc.perform(put("/api/roadmap/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 학기별_추천_과목을_인원수_없이_조회한다() throws Exception {
        given(recommendationQueryService.getRecommendations(MEMBER_ID))
                .willReturn(new RoadmapRecommendations(
                        "컴퓨터공학전공",
                        7,
                        List.of(new RoadmapRecommendations.Semester(
                                7,
                                List.of(new RoadmapRecommendations.Course(
                                        "CSC4018", "종합설계1", 3, "required:FIRST_MAJOR:CSC4018"))))));

        // 응답에 문서에 없는 항목이 생기면 실패하므로 인원수나 성적이 섞여 나가지 않는다.
        mockMvc.perform(get("/api/roadmap/recommendations"))
                .andExpect(status().isOk())
                .andDo(document(
                        "roadmap-recommendations",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.departmentName")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("학과명. 알 수 없으면 null"),
                                fieldWithPath("result.nextSemesterNumber").description("다음에 등록할 정규학기의 순서(1부터)"),
                                fieldWithPath("result.semesters[].number").description("몇 번째 정규학기인지"),
                                fieldWithPath("result.semesters[].courses[].courseCode")
                                        .description("학수번호"),
                                fieldWithPath("result.semesters[].courses[].name")
                                        .description("과목명"),
                                fieldWithPath("result.semesters[].courses[].credits")
                                        .description("학점"),
                                fieldWithPath("result.semesters[].courses[].requirementKey")
                                        .description("이 과목을 담을 졸업 요건 키"))));
    }

    private static RoadmapPlan plan() {
        return new RoadmapPlan(
                List.of(new RoadmapPlan.Semester("2027-1", 18, 1, false)),
                List.of(new RoadmapPlan.Course("a1", "free:FIRST_MAJOR", "2027-1", "자료구조", "CSE2017", "이산수학", 3, true)),
                List.of("rule:5"));
    }

    private static RoadmapReadModel result() {
        return new RoadmapReadModel(
                plan(),
                new PlannedGraduationView(
                        97,
                        130,
                        List.of(new PlannedGraduationView.Group(
                                "FIRST_MAJOR",
                                "제1전공",
                                12,
                                List.of(new PlannedGraduationView.Item(
                                        "required:FIRST_MAJOR:CSC4019",
                                        RequirementKey.Kind.REQUIRED,
                                        "종합설계2",
                                        0,
                                        List.of("전문"),
                                        List.of("required:FIRST_MAJOR:CSC4018"))))),
                        List.of(new PlannedGraduationView.Check("rule:5", "졸업논문을 제출해야 합니다.", false)),
                        List.of(new PlannedGraduationView.CourseResult(
                                "a1",
                                PlannedGraduationView.CodeStatus.OTHER_TYPE,
                                "학문기초",
                                List.of("자료구조 이전에 기초프로그래밍을 선이수해야 합니다."))),
                        false),
                0,
                new RoadmapReadModel.Freshman(2027, 100L, "첨단융합대학", "컴퓨터·AI학부", StudentTrack.ADVANCED));
    }

    private static List<FieldDescriptor> plan(String prefix) {
        return List.of(
                fieldWithPath(prefix + "semesters[].id").description("학기 (2027-1, 2027-하, 2027-2, 2027-동)"),
                fieldWithPath(prefix + "semesters[].goal")
                        .type(JsonFieldType.NUMBER)
                        .optional()
                        .description("직접 정한 목표 학점(정규 0~24, 계절 0~6). 자동으로 나누면 null"),
                fieldWithPath(prefix + "semesters[].goalOrder")
                        .type(JsonFieldType.NUMBER)
                        .optional()
                        .description("목표를 직접 정한 순서"),
                fieldWithPath(prefix + "semesters[].added").description("직접 추가한 학기인지 여부"),
                fieldWithPath(prefix + "courses[].id").description("과목 식별자(영문, 숫자, - 40자 이하)"),
                fieldWithPath(prefix + "courses[].requirementKey").description("담은 졸업 요건 키"),
                fieldWithPath(prefix + "courses[].semester").description("담은 학기"),
                fieldWithPath(prefix + "courses[].name").description("과목명(50자 이하)"),
                fieldWithPath(prefix + "courses[].courseCode").description("학수번호. 모르면 빈 문자열"),
                fieldWithPath(prefix + "courses[].alternative").description("못 잡으면 들을 과목(50자 이하)"),
                fieldWithPath(prefix + "courses[].credits").description("학점(1~4)"),
                fieldWithPath(prefix + "courses[].english").description("영어 강의인지 여부"),
                fieldWithPath(prefix + "checkedKeys[]").description("직접 확인했다고 표시한 요건 키"));
    }

    private static List<FieldDescriptor> responses() {
        return Stream.of(
                        List.of(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.earnedCredits").description("성적표의 총 취득 학점"),
                                fieldWithPath("result.targetCredits").description("졸업에 필요한 총 학점"),
                                fieldWithPath("result.groups[].courseType").description("이수구분 코드"),
                                fieldWithPath("result.groups[].name").description("이수구분 이름"),
                                fieldWithPath("result.groups[].remainingCredits")
                                        .description("성적표 기준 남은 학점(계획 미반영)"),
                                fieldWithPath("result.groups[].items[].key").description("졸업 요건 키"),
                                fieldWithPath("result.groups[].items[].kind")
                                        .description("REQUIRED(필수 과목), AREA(영역 학점), FREE(이수구분만 정한 과목)"),
                                fieldWithPath("result.groups[].items[].name").description("요건 이름"),
                                fieldWithPath("result.groups[].items[].remainingCredits")
                                        .description("영역 요건의 남은 학점. 그 밖에는 0"),
                                fieldWithPath("result.groups[].items[].areaNames")
                                        .description("학점이 쌓이는 영역"),
                                fieldWithPath("result.groups[].items[].prerequisiteKeys")
                                        .description("먼저 들어야 하는 남은 필수 과목의 요건 키"),
                                fieldWithPath("result.checks[].key").description("직접 확인할 요건 키"),
                                fieldWithPath("result.checks[].name").description("요건 이름"),
                                fieldWithPath("result.checks[].satisfied").description("계획한 과목으로 충족이 확인됐는지 여부"),
                                fieldWithPath("result.courseResults[].id").description("과목 식별자"),
                                fieldWithPath("result.courseResults[].codeStatus")
                                        .description(
                                                "NONE, CONFIRMED, UNREGISTERED, OTHER_TYPE, REQUIRED_COURSE, COMPLETED, SEMESTER_COMPLETED, DUPLICATED"),
                                fieldWithPath("result.courseResults[].classifiedAs")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("OTHER_TYPE일 때 실제 이수구분이나 영역"),
                                fieldWithPath("result.courseResults[].warnings").description("이 과목 때문에 어긋난 규칙 문구"),
                                fieldWithPath("result.completedSemesters").description("성적표의 등록 정규학기 수(계절학기 제외)"),
                                fieldWithPath("result.freshman")
                                        .type(JsonFieldType.OBJECT)
                                        .optional()
                                        .description("성적표가 없는 신입생이 고른 학과. 성적표로 판정했으면 null"),
                                fieldWithPath("result.freshman.admissionYear")
                                        .type(JsonFieldType.NUMBER)
                                        .optional()
                                        .description("입학년도"),
                                fieldWithPath("result.freshman.departmentId")
                                        .type(JsonFieldType.NUMBER)
                                        .optional()
                                        .description("학과 ID"),
                                fieldWithPath("result.freshman.collegeName")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("단과대학명"),
                                fieldWithPath("result.freshman.track")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("신입생이 고른 과정 (과정을 나누지 않는 학과면 null)"),
                                fieldWithPath("result.freshman.departmentName")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("학과명"),
                                fieldWithPath("result.accuracyWarning")
                                        .description("복수전공 2, 부전공, 편입 등 빠진 요건이 있을 수 있는지 여부")),
                        plan("result.plan."))
                .flatMap(List::stream)
                .toList();
    }
}
