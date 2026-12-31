package com.donggree.transcript.internal.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.curriculum.StudentTrack;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.transcript.internal.application.ReportDepartmentService;
import com.donggree.transcript.internal.application.query.TranscriptQueryService;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel.RawCourseRecord;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel.RawMeta;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel.RawSemesterGroup;
import com.donggree.user.UserLookupService;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class ReportDepartmentControllerTest extends RestDocsSupport {
    private final TranscriptQueryService transcriptQueryService = Mockito.mock(TranscriptQueryService.class);
    private final ReportDepartmentService reportDepartmentService = Mockito.mock(ReportDepartmentService.class);
    private final CurriculumLookupService curriculumLookupService = Mockito.mock(CurriculumLookupService.class);
    private final UserLookupService userLookupService = Mockito.mock(UserLookupService.class);
    private final TranscriptReportAssembler assembler =
            new TranscriptReportAssembler(transcriptQueryService, curriculumLookupService);

    @Override
    protected Object initController() {
        return new ReportDepartmentController(reportDepartmentService, userLookupService, assembler);
    }

    @Test
    void 로드맵을_켠_경우에만_학과_목록과_변경_경로를_등록한다() {
        var runner = new ApplicationContextRunner()
                .withBean(ReportDepartmentService.class, () -> reportDepartmentService)
                .withBean(UserLookupService.class, () -> userLookupService)
                .withBean(TranscriptReportAssembler.class, () -> assembler)
                .withUserConfiguration(ReportDepartmentController.class);
        runner.run(context -> assertThat(context).doesNotHaveBean(ReportDepartmentController.class));
        runner.withPropertyValues("app.features.roadmap=false")
                .run(context -> assertThat(context).doesNotHaveBean(ReportDepartmentController.class));
        runner.withPropertyValues("app.features.roadmap=true")
                .run(context -> assertThat(context).hasSingleBean(ReportDepartmentController.class));
    }

    // 검증 실패(VALID400_1) 등 예외 응답 봉투를 확인하기 위해 전역 예외 핸들러를 등록한다.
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
    void 고를_수_있는_학과를_조회한다() throws Exception {
        authenticate(1L);
        given(reportDepartmentService.findSelectable(1L))
                .willReturn(List.of(new DepartmentView(
                        20L, "공과대학", "산업시스템공학과", List.of(StudentTrack.ADVANCED, StudentTrack.GENERAL))));

        mockMvc.perform(get("/api/users/me/reports/departments"))
                .andExpect(status().isOk())
                .andDo(document(
                        "transcript-get-departments",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result[].id").description("학과 ID"),
                                fieldWithPath("result[].collegeName").description("단과대학명"),
                                fieldWithPath("result[].departmentName").description("학과명"),
                                fieldWithPath("result[].tracks")
                                        .description("골라야 하는 과정 (ADVANCED: 심화과정, GENERAL: 일반과정, 나누지 않는 학과면 빈 배열)"))));
    }

    @Test
    void 졸업_요건을_확인할_학과를_바꾸고_바뀐_학업_정보를_돌려준다() throws Exception {
        authenticate(1L);
        RawMeta rawMeta = new RawMeta(
                2023,
                10L,
                20L,
                StudentTrack.ADVANCED,
                null,
                null,
                null,
                null,
                null,
                null,
                "재학",
                3,
                new BigDecimal("3.50"),
                null,
                null,
                1,
                null,
                null);
        RawCourseRecord record = new RawCourseRecord(1L, "CSE1101", "프로그래밍기초", 3, null, "일교", "전공", "A+", false);
        given(transcriptQueryService.getTranscriptRawReport(1L))
                .willReturn(new TranscriptReportReadModel(
                        rawMeta, List.of(new RawSemesterGroup("2023-1", List.of(record)))));
        given(curriculumLookupService.findDepartmentNamesByIds(List.of(10L, 20L)))
                .willReturn(Map.of(10L, "컴퓨터·AI학부", 20L, "산업시스템공학과"));
        given(curriculumLookupService.findCollegeNameByDepartmentId(20L)).willReturn(Optional.of("공과대학"));

        mockMvc.perform(put("/api/users/me/reports/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":20,\"track\":\"ADVANCED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.meta.department").value("컴퓨터·AI학부"))
                .andExpect(jsonPath("$.result.meta.reportCollegeName").value("공과대학"))
                .andExpect(jsonPath("$.result.meta.reportDepartment").value("산업시스템공학과"))
                .andExpect(jsonPath("$.result.meta.reportTrack").value("ADVANCED"))
                .andExpect(jsonPath("$.result.courses[0].records[0].originalCourseType")
                        .value("전공"))
                .andDo(document(
                        "transcript-change-department",
                        requestFields(
                                fieldWithPath("track")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("고른 과정 (과정을 나누지 않는 학과면 null)"),
                                fieldWithPath("departmentId")
                                        .type(JsonFieldType.NUMBER)
                                        .optional()
                                        .description("졸업 요건을 확인할 학과 ID. null이면 성적표의 원래 학과로 되돌린다"))));

        then(reportDepartmentService).should().change(1L, 20L, StudentTrack.ADVANCED);

        mockMvc.perform(put("/api/users/me/reports/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":20,\"track\":\"WRONG\"}"))
                .andExpect(status().isBadRequest());
    }
}
