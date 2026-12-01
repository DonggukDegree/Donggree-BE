package com.donggree.user.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.donggree.user.internal.application.event.StaffApprovalRequestedEvent;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class DiscordStaffApprovalNotifierTest {

    private static final String WEBHOOK = "https://discord.example.invalid/api/webhooks/test";

    private final StaffApprovalRequestedEvent event = new StaffApprovalRequestedEvent(42L);

    @Test
    void 회원_ID와_관리자_화면_안내만_보내고_멘션은_막는다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(WEBHOOK))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.allowed_mentions.parse", Matchers.empty()))
                .andExpect(jsonPath("$.content", Matchers.containsString("교직원 승인 요청이 들어왔어요. 회원 #42\n")))
                .andExpect(jsonPath("$.content", Matchers.containsString("관리자 회원 관리 화면")))
                .andRespond(withSuccess());

        new DiscordStaffApprovalNotifier(new StaffNotificationProperties(WEBHOOK), builder.build())
                .notifyStaffApprovalRequested(event);

        server.verify();
    }

    @Test
    void 웹훅_주소가_없으면_보내지_않는다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        new DiscordStaffApprovalNotifier(new StaffNotificationProperties(" "), builder.build())
                .notifyStaffApprovalRequested(event);
        new DiscordStaffApprovalNotifier(new StaffNotificationProperties(null), builder.build())
                .notifyStaffApprovalRequested(event);

        server.verify();
    }

    @Test
    void 전송_실패는_가입에_영향을_주지_않도록_삼킨다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(WEBHOOK)).andRespond(withServerError());

        assertThatCode(() -> new DiscordStaffApprovalNotifier(new StaffNotificationProperties(WEBHOOK), builder.build())
                        .notifyStaffApprovalRequested(event))
                .doesNotThrowAnyException();
    }

    @Test
    void 닉네임_등_개인정보는_보내지_않는다() {
        assertThat(DiscordStaffApprovalNotifier.content(new StaffApprovalRequestedEvent(7L)))
                .isEqualTo("🙋 교직원 승인 요청이 들어왔어요. 회원 #7\n관리자 회원 관리 화면에서 승인 대기 교직원을 확인해주세요.");
    }
}
