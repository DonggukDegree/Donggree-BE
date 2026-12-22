package com.donggree.notification.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NotificationRulesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 12, 0);

    @Test
    void 광고와_야간과_매일_오는_게임_알림은_직접_켜야_받는다() {
        var defaults = NotificationPreferences.from(List.of());
        assertThat(defaults.accepts(NotificationTopic.CLUB)).isTrue();
        assertThat(defaults.accepts(NotificationTopic.MARKETING)).isFalse();
        assertThat(defaults.accepts(NotificationTopic.GAME)).isFalse();
        assertThat(defaults.allowsPushAt(LocalTime.of(20, 59))).isTrue();
        assertThat(defaults.allowsPushAt(LocalTime.of(21, 0))).isFalse();
        assertThat(defaults.allowsPushAt(LocalTime.of(7, 59))).isFalse();
        assertThat(defaults.allowsPushAt(LocalTime.of(8, 0))).isTrue();

        var night =
                NotificationPreferences.from(List.of(NotificationSetting.of(1L, NotificationTopic.NIGHT, true, NOW)));
        assertThat(night.allowsPushAt(LocalTime.of(23, 0))).isTrue();
    }

    @Test
    void 전체를_끄면_켜_둔_종류도_받지_않는다() {
        var off = NotificationPreferences.from(List.of(
                NotificationSetting.of(1L, NotificationTopic.ALL, false, NOW),
                NotificationSetting.of(1L, NotificationTopic.MARKETING, true, NOW)));
        assertThat(off.accepts(NotificationTopic.MARKETING)).isFalse();
        assertThat(off.accepts(NotificationTopic.CLUB)).isFalse();
    }

    @Test
    void 같은_값을_다시_보내도_처음_동의한_시각이_남는다() {
        var setting = NotificationSetting.of(1L, NotificationTopic.MARKETING, true, NOW);
        setting.change(true, NOW.plusDays(1));
        assertThat(setting.getChangedAt()).isEqualTo(NOW);
        setting.change(false, NOW.plusDays(2));
        assertThat(setting.getChangedAt()).isEqualTo(NOW.plusDays(2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://evil.example", "//evil.example", "/\\evil.example", "clubs", "", "/a b"})
    void 동그리_밖으로_나가는_링크는_거절한다(String link) {
        assertThatThrownBy(() -> new NotificationMessage(NotificationTopic.CLUB, "제목", link, "key"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 수신_설정_항목으로는_알림을_만들지_않는다() {
        assertThatThrownBy(() -> new NotificationMessage(NotificationTopic.ALL, "제목", "/", "key"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new NotificationMessage(NotificationTopic.CLUB, "제목", "/clubs/1?from=push", "key").link())
                .isEqualTo("/clubs/1?from=push");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://fcm.googleapis.com/fcm/send/abc:def",
                "https://web.push.apple.com/QGk",
                "https://updates.push.services.mozilla.com/wpush/v2/x",
                "https://wns2-par02p.notify.windows.com/w/?token=x"
            })
    void 브라우저_회사의_푸시_서버만_허용한다(String endpoint) {
        assertThat(PushEndpoint.isAllowed(endpoint)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "http://fcm.googleapis.com/x",
                "https://fcm.googleapis.com:8443/x",
                "https://user@fcm.googleapis.com/x",
                "https://fcm.googleapis.com.evil.example/x",
                "https://evilpush.apple.com/x",
                "https://localhost/x",
                "https://169.254.169.254/latest",
                "file:///etc/passwd",
                "not a url"
            })
    void 내부망이나_다른_서버_주소는_거절한다(String endpoint) {
        assertThat(PushEndpoint.isAllowed(endpoint)).isFalse();
    }
}
