package com.donggree.notification.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.delete;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.put;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.subsectionWithPath;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.notification.internal.application.NotificationService;
import com.donggree.notification.internal.application.PushSubscriptionService;
import com.donggree.notification.internal.application.command.PushSubscriptionCommand;
import com.donggree.notification.internal.application.readmodel.NotificationReadModel;
import com.donggree.notification.internal.domain.NotificationPreferences;
import com.donggree.notification.internal.domain.NotificationTopic;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class NotificationControllerTest extends RestDocsSupport {

    private static final Long MEMBER_ID = 1L;

    private final NotificationService notificationService = Mockito.mock(NotificationService.class);
    private final PushSubscriptionService subscriptionService = Mockito.mock(PushSubscriptionService.class);

    @Override
    protected Object initController() {
        return new NotificationController(notificationService, subscriptionService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @BeforeEach
    void login() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(MEMBER_ID, null, List.of()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 내_알림을_최신순으로_조회한다() throws Exception {
        given(notificationService.getNotifications(MEMBER_ID))
                .willReturn(List.of(new NotificationReadModel(
                        3L,
                        NotificationTopic.CLUB,
                        "찜한 소리마루 모집이 내일 끝나요",
                        "/clubs/1",
                        false,
                        LocalDateTime.of(2026, 12, 23, 10, 0))));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.notifications[0].topic").value("CLUB"))
                .andDo(document(
                        "notification-list",
                        responseFields(envelope(
                                fieldWithPath("result.notifications[]").description("알림(최신순, 최대 50건)"),
                                fieldWithPath("result.notifications[].id").description("알림 ID"),
                                fieldWithPath("result.notifications[].topic")
                                        .description("종류: SCHEDULE, REPORT, CLUB, MAP, GAME, POINT, NOTICE, MARKETING"),
                                fieldWithPath("result.notifications[].title").description("문구"),
                                fieldWithPath("result.notifications[].link").description("눌렀을 때 갈 동그리 안의 경로"),
                                fieldWithPath("result.notifications[].read").description("읽었는지"),
                                fieldWithPath("result.notifications[].createdAt")
                                        .description("받은 시각(한국 시간)")))));
    }

    @Test
    void 알림을_읽음으로_바꾼다() throws Exception {
        mockMvc.perform(post("/api/notifications/{notificationId}/read", 3))
                .andExpect(status().isOk())
                .andDo(document(
                        "notification-read",
                        pathParameters(parameterWithName("notificationId").description("알림 ID"))));
        verify(notificationService).markRead(MEMBER_ID, 3L);

        mockMvc.perform(post("/api/notifications/read"))
                .andExpect(status().isOk())
                .andDo(document("notification-read-all"));
        verify(notificationService).markAllRead(MEMBER_ID);
    }

    @Test
    void 알림을_지운다() throws Exception {
        mockMvc.perform(delete("/api/notifications/{notificationId}", 3))
                .andExpect(status().isOk())
                .andDo(document(
                        "notification-delete",
                        pathParameters(parameterWithName("notificationId").description("알림 ID"))));
        verify(notificationService).delete(MEMBER_ID, 3L);

        mockMvc.perform(delete("/api/notifications"))
                .andExpect(status().isOk())
                .andDo(document("notification-delete-all"));
        verify(notificationService).deleteAll(MEMBER_ID);
    }

    @Test
    void 수신_설정을_조회하고_한_항목을_바꾼다() throws Exception {
        var defaults = NotificationPreferences.from(List.of()).values();
        given(notificationService.getSettings(MEMBER_ID)).willReturn(defaults);
        given(notificationService.changeSetting(MEMBER_ID, NotificationTopic.MARKETING, true))
                .willReturn(defaults);

        mockMvc.perform(get("/api/notifications/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.settings.ALL").value(true))
                .andExpect(jsonPath("$.result.settings.MARKETING").value(false))
                .andDo(document(
                        "notification-settings",
                        responseFields(
                                envelope(subsectionWithPath("result.settings").description("항목별 켜짐 여부. ALL은 전체")))));
        mockMvc.perform(put("/api/notifications/settings/{topic}", "MARKETING")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"on\":true}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "notification-setting-change",
                        pathParameters(parameterWithName("topic").description("설정 항목")),
                        requestFields(fieldWithPath("on").description("켜면 true"))));
        verify(notificationService).changeSetting(MEMBER_ID, NotificationTopic.MARKETING, true);
    }

    @Test
    void 없는_항목이나_빈_값은_400이다() throws Exception {
        mockMvc.perform(put("/api/notifications/settings/{topic}", "UNKNOWN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"on\":true}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/notifications/settings/{topic}", "CLUB")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/notifications/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 공개_키를_받아_기기를_등록하고_해제한다() throws Exception {
        String endpoint = "https://fcm.googleapis.com/fcm/send/example";
        given(subscriptionService.getPublicKey()).willReturn("BP4z9KsN6n...");

        mockMvc.perform(get("/api/notifications/push-key"))
                .andExpect(status().isOk())
                .andDo(document(
                        "notification-push-key",
                        responseFields(envelope(
                                fieldWithPath("result.publicKey").description("웹 푸시 공개 키. 서버에 설정되지 않았으면 null")))));
        mockMvc.perform(put("/api/notifications/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\":\"" + endpoint + "\",\"p256dh\":\"BCVx\",\"auth\":\"BTBZ\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "notification-subscribe",
                        requestFields(
                                fieldWithPath("endpoint").description("브라우저가 준 푸시 주소"),
                                fieldWithPath("p256dh").description("기기 공개 키(base64url)"),
                                fieldWithPath("auth").description("기기 인증 값(base64url)"))));
        verify(subscriptionService).subscribe(MEMBER_ID, new PushSubscriptionCommand(endpoint, "BCVx", "BTBZ"));
        mockMvc.perform(delete("/api/notifications/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\":\"" + endpoint + "\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "notification-unsubscribe",
                        requestFields(fieldWithPath("endpoint").description("해제할 기기의 푸시 주소"))));
        verify(subscriptionService).unsubscribe(MEMBER_ID, endpoint);
    }

    static FieldDescriptor[] envelope(FieldDescriptor... fields) {
        var all = new java.util.ArrayList<>(List.of(
                fieldWithPath("isSuccess").description("성공 여부"),
                fieldWithPath("code").description("응답 코드"),
                fieldWithPath("message").description("응답 메시지")));
        all.addAll(List.of(fields));
        return all.toArray(FieldDescriptor[]::new);
    }
}
