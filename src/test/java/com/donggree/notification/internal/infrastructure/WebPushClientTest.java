package com.donggree.notification.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.donggree.notification.internal.application.PushClient.Result;
import com.donggree.notification.internal.domain.Notification;
import com.donggree.notification.internal.domain.NotificationTopic;
import com.donggree.notification.internal.domain.PushSubscription;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WebPushClientTest {

    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc:d%2Fef";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();

    @ParameterizedTest
    @CsvSource({"201,SENT", "404,GONE", "410,GONE", "302,FAILED", "429,FAILED", "500,FAILED"})
    void 암호화한_본문을_보내고_응답에_따라_결과를_나눈다(int status, Result expected) {
        server.expect(requestTo(ENDPOINT))
                .andExpect(header("Content-Encoding", "aes128gcm"))
                .andExpect(header("TTL", "86400"))
                .andExpect(header("Authorization", Matchers.startsWith("vapid t=")))
                .andRespond(withStatus(HttpStatus.valueOf(status)));

        assertThat(client(WebPushCryptoTest.SERVER_PRIVATE).push(device(ENDPOINT), notification()))
                .isEqualTo(expected);
        server.verify();
    }

    @Test
    void 키가_비었거나_잘못되면_공개_키를_주지_않고_보내지_않는다() {
        assertThat(client("").publicKey()).isNull();
        assertThat(client("%%%").publicKey()).isNull();
        assertThat(client("").push(device(ENDPOINT), notification())).isEqualTo(Result.FAILED);
        assertThat(client(WebPushCryptoTest.SERVER_PRIVATE).publicKey()).isEqualTo(WebPushCryptoTest.SERVER_PUBLIC);
    }

    @Test
    void 저장된_주소가_허용_목록을_벗어나면_요청하지_않는다() {
        assertThat(client(WebPushCryptoTest.SERVER_PRIVATE).push(device("https://localhost/x"), notification()))
                .isEqualTo(Result.FAILED);
        server.verify();
    }

    private WebPushClient client(String privateKey) {
        return new WebPushClient(
                new WebPushProperties(WebPushCryptoTest.SERVER_PUBLIC, privateKey, "https://donggree.site"),
                new ObjectMapper(),
                builder.build());
    }

    private static PushSubscription device(String endpoint) {
        PushSubscription device = Mockito.mock(PushSubscription.class);
        given(device.getEndpoint()).willReturn(endpoint);
        given(device.getP256dh()).willReturn(WebPushCryptoTest.DEVICE_PUBLIC);
        given(device.getAuth()).willReturn(WebPushCryptoTest.AUTH);
        return device;
    }

    private static Notification notification() {
        Notification notification = Mockito.mock(Notification.class);
        given(notification.getId()).willReturn(3L);
        given(notification.getTopic()).willReturn(NotificationTopic.CLUB);
        given(notification.getTitle()).willReturn("찜한 소리마루 모집이 내일 끝나요");
        given(notification.getLink()).willReturn("/clubs/1");
        return notification;
    }
}
