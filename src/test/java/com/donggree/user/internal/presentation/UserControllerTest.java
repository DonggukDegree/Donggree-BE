package com.donggree.user.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.user.ProfileCharacter;
import com.donggree.user.internal.application.UserCommandService;
import com.donggree.user.internal.application.UserQueryService;
import com.donggree.user.internal.application.command.OnboardingCommand;
import com.donggree.user.internal.application.command.UpdateUserInfoCommand;
import com.donggree.user.internal.application.readmodel.UserInfoReadModel;
import com.donggree.user.internal.domain.enums.MemberType;
import com.donggree.user.internal.domain.enums.Role;
import com.donggree.user.internal.presentation.dto.OnboardingRequest;
import com.donggree.user.internal.presentation.dto.UserInfoUpdateRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class UserControllerTest extends RestDocsSupport {

    private final UserQueryService userQueryService = Mockito.mock(UserQueryService.class);
    private final UserCommandService userCommandService = Mockito.mock(UserCommandService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    protected Object initController() {
        return new UserController(userQueryService, userCommandService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 온보딩_정보를_저장한다() throws Exception {
        Long memberId = 1L;
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(memberId, null, Collections.emptyList()));

        OnboardingRequest request = new OnboardingRequest(MemberType.STUDENT, "2023123456", "하승연", null);

        mockMvc.perform(post("/api/users/me/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("COMMON200_1"))
                .andExpect(jsonPath("$.result").isEmpty())
                .andDo(document(
                        "user-onboarding",
                        requestFields(
                                fieldWithPath("memberType")
                                        .description("회원 유형. STUDENT(동국대 학생)·STAFF(교직원, 관리자 승인 대기로 시작)·EXTERNAL(외부인)"),
                                fieldWithPath("studentId")
                                        .optional()
                                        .description(
                                                "학번(10자 이하). STUDENT면 필수(없으면 400 USER400_2), STAFF·EXTERNAL이면 무시하고 저장하지 않음"),
                                fieldWithPath("name").description("이름"),
                                fieldWithPath("staffDepartment")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("담당 학과(100자 이하, 자유 입력). STAFF만 저장하고 다른 유형이면 무시")),
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result").description("없음"))));

        Mockito.verify(userCommandService)
                .completeOnboarding(memberId, new OnboardingCommand(MemberType.STUDENT, "2023123456", "하승연", null));
    }

    @Test
    void 회원_유형_없이_온보딩하면_검증에_실패한다() throws Exception {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        mockMvc.perform(post("/api/users/me/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":\"2023123456\",\"name\":\"하승연\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALID400_1"))
                .andExpect(jsonPath("$.result.memberType").exists());
        Mockito.verifyNoInteractions(userCommandService);
    }

    @Test
    void 담당_학과가_100자를_넘으면_온보딩_검증에_실패한다() throws Exception {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        mockMvc.perform(post("/api/users/me/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberType\":\"STAFF\",\"name\":\"김교수\",\"staffDepartment\":\"" + "가".repeat(101)
                                + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result.staffDepartment").exists());
        Mockito.verifyNoInteractions(userCommandService);
    }

    @Test
    void 교직원은_학번_없이_온보딩_요청을_보낼_수_있다() throws Exception {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        mockMvc.perform(
                        post("/api/users/me/onboarding")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"memberType\":\"STAFF\",\"studentId\":null,\"name\":\"김교수\",\"staffDepartment\":\"컴퓨터·AI학부\"}"))
                .andExpect(status().isOk());
        Mockito.verify(userCommandService)
                .completeOnboarding(1L, new OnboardingCommand(MemberType.STAFF, null, "김교수", "컴퓨터·AI학부"));
    }

    @Test
    void 사용자_정보를_조회한다() throws Exception {
        Long memberId = 1L;
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(memberId, null, Collections.emptyList()));

        given(userQueryService.getUserInfo(memberId))
                .willReturn(new UserInfoReadModel(
                        "2023123456", "하승연", "하승연", false, true, Role.STUDENT, false, true, null));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("COMMON200_1"))
                .andExpect(jsonPath("$.result.studentId").value("2023123456"))
                .andExpect(jsonPath("$.result.name").value("하승연"))
                .andExpect(jsonPath("$.result.nickname").value("하승연"))
                .andExpect(jsonPath("$.result.identityVerified").value(false))
                .andExpect(jsonPath("$.result.schoolEmailVerified").value(true))
                .andDo(document(
                        "user-info",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.studentId")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("학번. 교직원·외부인은 null"),
                                fieldWithPath("result.name").description("이름"),
                                fieldWithPath("result.nickname").description("닉네임"),
                                fieldWithPath("result.identityVerified").description("PDF 본인 인증 완료 여부"),
                                fieldWithPath("result.schoolEmailVerified").description("학교 이메일 인증 완료 여부"),
                                fieldWithPath("result.memberType")
                                        .description(
                                                "회원 유형. STUDENT·STAFF·EXTERNAL·SUPER_ADMIN. 온보딩 전이면 STUDENT이므로 onboarded로 구분"),
                                fieldWithPath("result.staffApproved")
                                        .description("관리자 승인을 받은 교직원인지(교직원 배지). 승인 대기 교직원은 false"),
                                fieldWithPath("result.onboarded").description("온보딩 완료 여부"),
                                fieldWithPath("result.profileCharacter")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("회원이 고른 프로필 캐릭터. 고르지 않았으면 null"))));
    }

    @Test
    void 사용자_정보를_수정한다() throws Exception {
        Long memberId = 1L;
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(memberId, null, Collections.emptyList()));

        UserInfoUpdateRequest request = new UserInfoUpdateRequest("2023123456", "하승연", "동동이", null, null);

        given(userCommandService.updateUserInfo(
                        memberId, new UpdateUserInfoCommand(null, "2023123456", "하승연", "동동이", null)))
                .willReturn(new UserInfoReadModel(
                        "2023123456", "하승연", "동동이", false, true, Role.STUDENT, false, true, null));

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("COMMON200_1"))
                .andExpect(jsonPath("$.result.studentId").value("2023123456"))
                .andExpect(jsonPath("$.result.name").value("하승연"))
                .andExpect(jsonPath("$.result.nickname").value("동동이"))
                .andExpect(jsonPath("$.result.identityVerified").value(false))
                .andExpect(jsonPath("$.result.schoolEmailVerified").value(true))
                .andDo(document(
                        "user-info-update",
                        requestFields(
                                fieldWithPath("studentId")
                                        .optional()
                                        .description("학번(10자 이하). 동국대 학생(SUPER_ADMIN 포함, 외부인→학생 변경 포함)이면 필수"
                                                + "(없으면 400 USER400_2), 교직원·외부인이면 무시"),
                                fieldWithPath("name").description("이름"),
                                fieldWithPath("nickname").description("닉네임"),
                                fieldWithPath("memberType")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("바꿀 회원 유형(STUDENT·STAFF·EXTERNAL). null이거나 지금과 같으면 유지."
                                                + " 외부인만 STUDENT 또는 STAFF(승인 대기)로 바꿀 수 있고, 그 밖의 변경은 409(USER409_5)"),
                                fieldWithPath("staffDepartment")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("담당 학과(100자 이하). 외부인이 STAFF로 바꿀 때만 저장하고 그 밖에는 무시")),
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.studentId")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("학번. 교직원·외부인은 null"),
                                fieldWithPath("result.name").description("이름"),
                                fieldWithPath("result.nickname").description("닉네임"),
                                fieldWithPath("result.identityVerified").description("PDF 본인 인증 완료 여부"),
                                fieldWithPath("result.schoolEmailVerified").description("학교 이메일 인증 완료 여부"),
                                fieldWithPath("result.memberType")
                                        .description(
                                                "회원 유형. STUDENT·STAFF·EXTERNAL·SUPER_ADMIN. 온보딩 전이면 STUDENT이므로 onboarded로 구분"),
                                fieldWithPath("result.staffApproved")
                                        .description("관리자 승인을 받은 교직원인지(교직원 배지). 승인 대기 교직원은 false"),
                                fieldWithPath("result.onboarded").description("온보딩 완료 여부"),
                                fieldWithPath("result.profileCharacter")
                                        .optional()
                                        .type(JsonFieldType.STRING)
                                        .description("회원이 고른 프로필 캐릭터. 고르지 않았으면 null"))));
    }

    @Test
    void 회원_탈퇴를_처리한다() throws Exception {
        Long memberId = 1L;
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(memberId, null, Collections.emptyList()));

        mockMvc.perform(delete("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("COMMON200_1"))
                .andExpect(jsonPath("$.result").isEmpty())
                .andDo(document(
                        "user-delete",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result").description("없음"))));

        Mockito.verify(userCommandService).deleteUser(memberId);
    }

    @Test
    void 프로필_캐릭터를_고른다() throws Exception {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        mockMvc.perform(put("/api/users/me/profile-character")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"character\":\"PARTY\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "user-profile-character",
                        requestFields(fieldWithPath("character")
                                .description("고른 캐릭터. 1단계 SCHOOL·PARTY·MUSIC, 2단계 LOVE·SALUTE·PHOTO,"
                                        + " 3단계 LAPTOP·STUDY·COFFEE, 4단계 GRADUATE·JOBS·LOUNGE")),
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result").description("없음"))));

        Mockito.verify(userCommandService).chooseProfileCharacter(1L, ProfileCharacter.PARTY);
    }

    @Test
    void 없는_프로필_캐릭터는_400이다() throws Exception {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        for (String body : new String[] {"{}", "{\"character\":\"STAFF\"}"}) {
            mockMvc.perform(put("/api/users/me/profile-character")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
        Mockito.verifyNoInteractions(userCommandService);
    }
}
