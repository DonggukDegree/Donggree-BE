package com.donggree.club.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.donggree.club.internal.application.event.ClubRequestSubmittedEvent;
import com.donggree.club.internal.domain.enums.ClubRequestType;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class DiscordClubRequestNotifierTest {

    private static final String WEBHOOK = "https://discord.example.invalid/api/webhooks/club";

    private final ClubRequestSubmittedEvent event =
            new ClubRequestSubmittedEvent(12L, ClubRequestType.REGISTER, "별자리 탐험대");

    @Test
    void 요청_종류_동아리_이름_요청_ID와_관리자_화면_안내만_보내고_멘션은_막는다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(WEBHOOK))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.allowed_mentions.parse", Matchers.empty()))
                .andExpect(jsonPath("$.content", Matchers.containsString("동아리 신규 등록 요청이 들어왔어요. 「별자리 탐험대」 요청 #12\n")))
                .andExpect(jsonPath("$.content", Matchers.containsString("관리자 동아리 관리 화면")))
                .andRespond(withSuccess());

        new DiscordClubRequestNotifier(new ClubNotificationProperties(WEBHOOK), builder.build())
                .notifyClubRequestSubmitted(event);

        server.verify();
    }

    @Test
    void 요청_종류별_문구를_쓴다() {
        assertThat(DiscordClubRequestNotifier.content(new ClubRequestSubmittedEvent(3L, ClubRequestType.EDIT, "소리마루")))
                .startsWith("📮 동아리 정보 수정 요청");
        assertThat(DiscordClubRequestNotifier.content(
                        new ClubRequestSubmittedEvent(4L, ClubRequestType.RECRUITMENT, "소리마루")))
                .startsWith("📮 동아리 모집 등록 요청");
    }

    @Test
    void 동아리_이름의_줄바꿈_마크다운_기호를_지우고_길이를_줄인다() {
        assertThat(DiscordClubRequestNotifier.safeName("**굵게**\n@everyone [링크](x)"))
                .isEqualTo("굵게 everyone 링크x");
        assertThat(DiscordClubRequestNotifier.safeName("가".repeat(50))).isEqualTo("가".repeat(40) + "…");
        assertThat(DiscordClubRequestNotifier.safeName(" ")).isEqualTo("이름 없음");
        assertThat(DiscordClubRequestNotifier.safeName(null)).isEqualTo("이름 없음");
    }

    @Test
    void 웹훅_주소가_없으면_보내지_않는다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        new DiscordClubRequestNotifier(new ClubNotificationProperties(" "), builder.build())
                .notifyClubRequestSubmitted(event);
        new DiscordClubRequestNotifier(new ClubNotificationProperties(null), builder.build())
                .notifyClubRequestSubmitted(event);

        server.verify();
    }

    @Test
    void 전송_실패는_요청_접수에_영향을_주지_않도록_삼킨다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(WEBHOOK)).andRespond(withServerError());

        assertThatCode(() -> new DiscordClubRequestNotifier(new ClubNotificationProperties(WEBHOOK), builder.build())
                        .notifyClubRequestSubmitted(event))
                .doesNotThrowAnyException();
        server.verify();
    }
}
