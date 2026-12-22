package com.donggree.notification.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.support.RestDocsSupport;
import com.donggree.notification.internal.application.AdminNotificationService;
import com.donggree.notification.internal.application.command.AdminNotificationCommand;
import com.donggree.notification.internal.domain.NotificationTopic;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;

class AdminNotificationControllerTest extends RestDocsSupport {

    private final AdminNotificationService service = Mockito.mock(AdminNotificationService.class);

    @Override
    protected Object initController() {
        return new AdminNotificationController(service);
    }

    @Test
    void 관리자가_알림을_발송한다() throws Exception {
        given(service.send(new AdminNotificationCommand(NotificationTopic.SCHEDULE, "내일 수강신청이 시작돼요", "/roadmap")))
                .willReturn(128);

        mockMvc.perform(post("/api/admin/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"SCHEDULE\",\"title\":\" 내일 수강신청이 시작돼요 \",\"link\":\"/roadmap\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.sentCount").value(128))
                .andDo(document(
                        "admin-notification-send",
                        requestFields(
                                fieldWithPath("topic").description("알림 종류(ALL, NIGHT 제외)"),
                                fieldWithPath("title").description("문구(1~100자)"),
                                fieldWithPath("link").description("눌렀을 때 갈 동그리 안의 경로")),
                        responseFields(NotificationControllerTest.envelope(
                                fieldWithPath("result.sentCount").description("알림을 새로 만든 회원 수")))));
    }
}
