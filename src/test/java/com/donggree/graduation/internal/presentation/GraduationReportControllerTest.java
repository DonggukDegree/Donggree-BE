package com.donggree.graduation.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.queryParameters;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.curriculum.CourseType;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.graduation.internal.application.exception.GraduationErrorCode;
import com.donggree.graduation.internal.application.exception.ReportUnavailableReason;
import com.donggree.graduation.internal.application.exception.ReportUnavailableResult;
import com.donggree.graduation.internal.application.query.GraduationQueryService;
import com.donggree.graduation.internal.application.readmodel.AreaDetailReadModel;
import com.donggree.graduation.internal.application.readmodel.AreaDetailReadModel.AreaSection;
import com.donggree.graduation.internal.application.readmodel.AreaDetailReadModel.CourseItem;
import com.donggree.graduation.internal.application.readmodel.AreaDetailReadModel.CreditStatus;
import com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel;
import com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel.AdditionalNotice;
import com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel.AreaOverview;
import com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel.Summary;
import com.donggree.user.UserLookupService;
import com.donggree.user.internal.application.exception.UserErrorCode;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class GraduationReportControllerTest extends RestDocsSupport {

    private final GraduationQueryService graduationQueryService = Mockito.mock(GraduationQueryService.class);
    private final UserLookupService userLookupService = Mockito.mock(UserLookupService.class);

    @Override
    protected Object initController() {
        return new GraduationReportController(graduationQueryService, userLookupService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Long memberId) {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(memberId, null, Collections.emptyList()));
    }

    @Test
    void 동국대_학생이_아니면_학업_리포트와_영역별_현황을_403으로_막는다() throws Exception {
        Long memberId = 1L;
        authenticate(memberId);
        Mockito.doThrow(new GeneralException(UserErrorCode.DONGGUK_STUDENT_ONLY))
                .when(userLookupService)
                .requireDonggukStudent(memberId);

        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER403_2"))
                .andExpect(jsonPath("$.message").value("동국대 학생만 이용할 수 있어요."));
        mockMvc.perform(get("/api/reports").param("courseType", "FIRST_MAJOR"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER403_2"));
        Mockito.verifyNoInteractions(graduationQueryService);
    }

    @Test
    void 학업_리포트를_조회한다() throws Exception {
        Long memberId = 1L;
        authenticate(memberId);

        Summary summary =
                new Summary(72, 98, 130, 32, new BigDecimal("3.50"), false, List.of("총 평점평균이 2.0 이상이어야 합니다."));

        List<AreaOverview> areaOverviews = List.of(
                new AreaOverview("COMMON_GENERAL", "공통교양", 100, 0, true),
                new AreaOverview("ACADEMIC_FOUNDATION", "학문기초", 90, 3, false),
                new AreaOverview("FIRST_MAJOR", "제1전공", 80, 12, false));

        given(graduationQueryService.getReport(memberId))
                .willReturn(new GraduationReportReadModel(
                        summary,
                        areaOverviews,
                        false,
                        true,
                        List.of(new AdditionalNotice(10L, "첨단융합대학", "컴퓨터·AI학부", "ADVANCED", 2023, 2025, "추가 안내 문구"))));

        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andDo(document(
                        "graduation-get-report",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.summary.achievementRate").description("전체 졸업 달성률 (0~100)"),
                                fieldWithPath("result.summary.earnedCredits").description("현재 이수 학점"),
                                fieldWithPath("result.summary.targetCredits").description("목표 이수 학점"),
                                fieldWithPath("result.summary.remainingCredits").description("잔여 학점"),
                                fieldWithPath("result.summary.gpa")
                                        .type(JsonFieldType.NUMBER)
                                        .description("총 평점 평균"),
                                fieldWithPath("result.summary.graduated").description("졸업 판정 여부"),
                                fieldWithPath("result.summary.unsatisfiedReasons")
                                        .description("졸업요건 부문 미충족 사유 목록"),
                                fieldWithPath("result.areaOverviews[].courseType")
                                        .description("이수 구분 코드 (COMMON_GENERAL, ACADEMIC_FOUNDATION 등)"),
                                fieldWithPath("result.areaOverviews[].courseTypeName")
                                        .description("이수 구분 한국어 명칭"),
                                fieldWithPath("result.areaOverviews[].achievementRate")
                                        .description("해당 영역의 학점 달성률 (0~100)"),
                                fieldWithPath("result.areaOverviews[].remainingCredits")
                                        .description("해당 영역의 잔여 학점"),
                                fieldWithPath("result.areaOverviews[].satisfied")
                                        .description("해당 영역의 요건 충족 여부"),
                                fieldWithPath("result.hasUnsupportedMajor")
                                        .description("복수전공 판정 누락·복수전공 2·부전공·편입으로 정확도 경고가 필요한지 여부"),
                                fieldWithPath("result.englishPassed")
                                        .description(
                                                "영어패스제 결과 (PASS=true / FAIL=false / 미기재=null). 졸업 규칙으로 판정하지 않아 충족 여부에 영향이 없고, false일 때만 리포트 유의사항 문구를 띄운다."),
                                fieldWithPath("result.additionalNotices[].requirementSetId")
                                        .description("추가 확인사항이 설정된 졸업 요건 세트 ID"),
                                fieldWithPath("result.additionalNotices[].collegeName")
                                        .optional()
                                        .description("단과대명"),
                                fieldWithPath("result.additionalNotices[].departmentName")
                                        .optional()
                                        .description("학과명"),
                                fieldWithPath("result.additionalNotices[].track")
                                        .optional()
                                        .description("적용 과정 (ALL, GENERAL, ADVANCED)"),
                                fieldWithPath("result.additionalNotices[].yearStart")
                                        .description("적용 시작 연도"),
                                fieldWithPath("result.additionalNotices[].yearEnd")
                                        .description("적용 종료 연도"),
                                fieldWithPath("result.additionalNotices[].content")
                                        .description("학생에게 표시할 추가 확인사항"))));
    }

    @Test
    void 존재하지_않는_리포트_조회_시_404를_반환한다() throws Exception {
        Long memberId = 999L;
        authenticate(memberId);

        given(graduationQueryService.getReport(memberId))
                .willThrow(new GeneralException(GraduationErrorCode.REPORT_NOT_FOUND));

        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("GRADUATION404_1"));
    }

    @Test
    void 적용_가능한_졸업_요건이_없으면_404와_요건_없음_사유를_반환한다() throws Exception {
        Long memberId = 1L;
        authenticate(memberId);

        given(graduationQueryService.getReport(memberId))
                .willThrow(new GeneralException(
                        GraduationErrorCode.REQUIREMENT_SET_NOT_FOUND,
                        ReportUnavailableResult.of(ReportUnavailableReason.REQUIREMENT_SET_MISSING)));

        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("GRADUATION404_2"))
                .andExpect(jsonPath("$.result.reason").value("REQUIREMENT_SET_MISSING"))
                .andDo(document("graduation-get-report-no-requirement-set", reportUnavailableFields()));
    }

    @Test
    void 성적표의_학과를_식별하지_못하면_같은_404에_학과_미식별_사유를_반환한다() throws Exception {
        Long memberId = 1L;
        authenticate(memberId);

        given(graduationQueryService.getReport(memberId))
                .willThrow(new GeneralException(
                        GraduationErrorCode.REQUIREMENT_SET_NOT_FOUND,
                        ReportUnavailableResult.of(ReportUnavailableReason.DEPARTMENT_UNRESOLVED)));

        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GRADUATION404_2"))
                .andExpect(jsonPath("$.result.reason").value("DEPARTMENT_UNRESOLVED"))
                .andDo(document("graduation-get-report-department-unresolved", reportUnavailableFields()));
    }

    private static org.springframework.restdocs.payload.ResponseFieldsSnippet reportUnavailableFields() {
        return responseFields(
                fieldWithPath("isSuccess").description("요청 성공 여부 (false)"),
                fieldWithPath("code").description("응답 코드 (GRADUATION404_2)"),
                fieldWithPath("message").description("응답 메시지 (적용 가능한 졸업 요건을 찾을 수 없습니다.)"),
                fieldWithPath("result").description("판정 불가 세부 사유"),
                fieldWithPath("result.reason")
                        .description("DEPARTMENT_UNRESOLVED: 성적표의 주전공 학과를 등록된 학과와 연결하지 못함, "
                                + "REQUIREMENT_SET_MISSING: 학과·적용 입학년도·공학인증 조건의 활성 졸업 요건 세트 없음"));
    }

    @Test
    void 영역별_이수_현황을_조회한다() throws Exception {
        Long memberId = 1L;
        authenticate(memberId);

        List<CourseItem> 동국인성Items = List.of(
                new CourseItem("불교와인간", 2, "SATISFIED", null, "A+", null),
                new CourseItem("자아와명상1", 2, "OPTIONAL", null, "B0", null));
        List<CourseItem> 자기계발Items = List.of(
                new CourseItem("진로탐색과비전", 1, "OPTIONAL", null, "P", null),
                new CourseItem("실험", 2, "OPTIONAL", List.of("물리실험", "화학실험"), null, List.of("A0", "B+")));

        // 여러 영역을 합산해 판정하는 규칙(ex. 21세기시민·지역연구·미래위험사회와안전 중 2학점)은
        // 목표학점을 어느 한 영역에 귀속시킬 수 없으므로 섹션 targetCredits는 0이고,
        // 요건 자체는 unsatisfiedReasons에 규칙명으로 노출된다.
        List<CourseItem> 지역연구Items = List.of(new CourseItem("동남아지역연구", 1, "OPTIONAL", null, "A0", null));

        List<AreaSection> areaSections = List.of(
                new AreaSection("동국인성", 4, 0, true, 동국인성Items),
                new AreaSection("자기계발", 3, 0, true, 자기계발Items),
                new AreaSection("지역연구", 1, 0, false, 지역연구Items));

        AreaDetailReadModel response = new AreaDetailReadModel(
                areaSections,
                List.of("21세기시민·지역연구·미래위험사회와안전 중 2학점 이상 이수해야 합니다."),
                new CreditStatus(17, 17, 0),
                new BigDecimal("3.81"));

        given(graduationQueryService.getAreaDetail(memberId, CourseType.COMMON_GENERAL))
                .willReturn(response);

        mockMvc.perform(get("/api/reports").param("courseType", "COMMON_GENERAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andDo(document(
                        "graduation-get-area-detail",
                        queryParameters(parameterWithName("courseType")
                                .description(
                                        "이수 구분 코드 (COMMON_GENERAL, ACADEMIC_FOUNDATION, FIRST_MAJOR, LIBERAL_ARTS 등)")),
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.areaDetails[].areaName").description("영역(areaType) 이름"),
                                fieldWithPath("result.areaDetails[].earnedCredits")
                                        .description("해당 영역 이수 학점"),
                                fieldWithPath("result.areaDetails[].targetCredits")
                                        .description("해당 영역 최소 목표 학점 (규칙이 없으면 0)"),
                                fieldWithPath("result.areaDetails[].satisfied").description("해당 영역 필수 요건 충족 여부"),
                                fieldWithPath("result.areaDetails[].items[].title")
                                        .description("과목명 또는 소분류 별명"),
                                fieldWithPath("result.areaDetails[].items[].credit")
                                        .description("이수 학점 (미이수 필수과목 placeholder는 0, F·NP 수강 기록은 수강 학점이며 "
                                                + "영역·이수구분 이수 학점 합계에는 미포함)"),
                                fieldWithPath("result.areaDetails[].items[].status")
                                        .description("SATISFIED(필수 이수) | UNSATISFIED(필수 미이수) | OPTIONAL(선택 이수)"),
                                fieldWithPath("result.areaDetails[].items[].detail")
                                        .type(JsonFieldType.ARRAY)
                                        .optional()
                                        .description("소분류 별명인 경우 실제 수강 과목명 목록, 단일 과목이면 null"),
                                fieldWithPath("result.areaDetails[].items[].grade")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("단일 과목 성적 (A+, A0, ... F, P, NP). 소분류 묶음·미이수 필수과목은 null"),
                                fieldWithPath("result.areaDetails[].items[].detailGrades")
                                        .type(JsonFieldType.ARRAY)
                                        .optional()
                                        .description("detail과 같은 순서의 과목별 성적, detail이 null이면 null"),
                                fieldWithPath("result.unsatisfiedReasons")
                                        .description("해당 courseType에서 미충족된 졸업 규칙 사유 목록"),
                                fieldWithPath("result.creditStatus.earnedCredits")
                                        .description("해당 courseType 총 이수 학점"),
                                fieldWithPath("result.creditStatus.targetCredits")
                                        .description("해당 courseType 최소 목표 학점"),
                                fieldWithPath("result.creditStatus.remainingCredits")
                                        .description("해당 courseType 잔여 학점"),
                                fieldWithPath("result.gpa")
                                        .type(JsonFieldType.NUMBER)
                                        .optional()
                                        .description("해당 courseType 평점 평균 (P·NP 제외, F 포함, 소수 둘째 자리). "
                                                + "계산할 학점이 없으면 null"))));
    }

    @Test
    void 영역별_이수_현황_조회_시_성적표_없으면_404를_반환한다() throws Exception {
        Long memberId = 999L;
        authenticate(memberId);

        given(graduationQueryService.getAreaDetail(memberId, CourseType.COMMON_GENERAL))
                .willThrow(new GeneralException(GraduationErrorCode.REPORT_NOT_FOUND));

        mockMvc.perform(get("/api/reports").param("courseType", "COMMON_GENERAL"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("GRADUATION404_1"));
    }
}
