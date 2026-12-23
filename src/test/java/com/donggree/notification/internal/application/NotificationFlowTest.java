package com.donggree.notification.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.donggree.club.event.ClubRecruitmentNoticeEvent;
import com.donggree.club.event.ClubRequestApprovedEvent;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.notification.internal.application.command.AdminNotificationCommand;
import com.donggree.notification.internal.application.command.PushSubscriptionCommand;
import com.donggree.notification.internal.application.readmodel.NotificationReadModel;
import com.donggree.notification.internal.domain.NotificationMessage;
import com.donggree.notification.internal.domain.NotificationTopic;
import com.donggree.notification.internal.domain.PushSubscriptionRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 다른 모듈의 이벤트가 알림 목록과 기기 전송까지 이어지는지 실제 이벤트 저장소와 DB로 확인한다. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.jpa.show-sql=false", "app.features.notification=true"})
class NotificationFlowTest {

    private static final String P256DH =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    private static final LocalDateTime NOON = LocalDateTime.of(2026, 12, 23, 12, 0);

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationSender sender;

    @Autowired
    private AdminNotificationService adminNotificationService;

    @Autowired
    private PushSubscriptionService subscriptionService;

    @Autowired
    private PushSubscriptionRepository subscriptionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private PushClient pushClient;

    @MockitoBean
    private NotificationClock clock;

    @BeforeEach
    void reset() {
        jdbcTemplate.execute("TRUNCATE notification, notification_setting, push_subscription");
        given(clock.now()).willReturn(NOON);
        given(pushClient.publicKey()).willReturn("key");
        given(pushClient.push(any(), any())).willReturn(PushClient.Result.SENT);
    }

    @Test
    void 가장_긴_이름의_찜한_동아리_마감_소식도_저장하고_기기로_보낸다() {
        subscribe(1L, "a");
        // 동아리 이름 최대 길이(30자)와 큰 ID여도 이벤트 저장 칸(255자)에 들어가야 한다.
        var event = new ClubRecruitmentNoticeEvent(1L, 9_999_999_999L, 9_999_999_999L, "가".repeat(30), true);
        publish(event);
        await(() -> notificationService.getNotifications(1L).size() == 1);
        publish(event);

        verify(pushClient, timeout(5000)).push(any(), any());
        assertThat(notificationService.getNotifications(1L)).singleElement().satisfies(item -> {
            assertThat(item.title()).isEqualTo("찜한 " + "가".repeat(30) + " 모집이 내일 끝나요");
            assertThat(item.link()).isEqualTo("/clubs/9999999999");
            assertThat(item.read()).isFalse();
        });
    }

    @Test
    void 동아리_요청이_승인되면_요청한_회원에게_알린다() {
        publish(new ClubRequestApprovedEvent(2L, 7L, true, null, null));
        await(() -> !notificationService.getNotifications(2L).isEmpty());
        assertThat(notificationService.getNotifications(2L).getFirst().title()).isEqualTo("동아리 요청이 승인됐어요");
    }

    @Test
    void 종류를_끄면_만들지_않고_밤에는_목록에만_남긴다() {
        subscribe(3L, "c");
        notificationService.changeSetting(3L, NotificationTopic.CLUB, false);
        assertThat(sender.send(3L, message("off"))).isFalse();

        given(clock.now()).willReturn(NOON.withHour(22));
        notificationService.changeSetting(3L, NotificationTopic.CLUB, true);
        assertThat(sender.send(3L, message("night"))).isTrue();
        verify(pushClient, timeout(5000).atLeastOnce()).publicKey();
        settle();
        verify(pushClient, never()).push(any(), any());
        assertThat(notificationService.getNotifications(3L)).hasSize(1);
    }

    @Test
    void 만료된_기기는_지운다() {
        subscribe(4L, "d");
        given(pushClient.push(any(), any())).willReturn(PushClient.Result.GONE);
        sender.send(4L, message("gone"));
        await(() -> subscriptionRepository
                .findByMemberIdOrderByCreatedAtDescIdDesc(4L)
                .isEmpty());
    }

    @Test
    void 관리자_발송은_종류를_켠_기기_등록_회원에게만_하루_한_번_간다() {
        subscribe(5L, "e");
        subscribe(6L, "f");
        notificationService.changeSetting(6L, NotificationTopic.MARKETING, true);
        var command = new AdminNotificationCommand(NotificationTopic.MARKETING, "포인트 두 배", "/my-page/points");

        assertThat(adminNotificationService.send(command)).isEqualTo(1);
        assertThat(adminNotificationService.send(command)).isZero();
        assertThat(notificationService.getNotifications(5L)).isEmpty();
        assertThat(notificationService.getNotifications(6L))
                .extracting(NotificationReadModel::title)
                .containsExactly("(광고) 포인트 두 배");
        assertThatThrownBy(() -> adminNotificationService.send(
                        new AdminNotificationCommand(NotificationTopic.NOTICE, "공지", "https://evil.example")))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 읽음은_본인_알림만_바꾼다() {
        sender.send(7L, message("mine"));
        Long id = notificationService.getNotifications(7L).getFirst().id();
        notificationService.markRead(8L, id);
        assertThat(notificationService.getNotifications(7L).getFirst().read()).isFalse();
        notificationService.markRead(7L, id);
        assertThat(notificationService.getNotifications(7L).getFirst().read()).isTrue();
    }

    @Test
    void 지우면_본인_목록에서만_빠지고_같은_소식은_다시_오지_않는다() {
        sender.send(12L, message("first"));
        sender.send(12L, message("second"));
        Long id = notificationService.getNotifications(12L).getFirst().id();
        notificationService.delete(13L, id);
        assertThat(notificationService.getNotifications(12L)).hasSize(2);
        notificationService.delete(12L, id);
        assertThat(notificationService.getNotifications(12L)).hasSize(1);
        notificationService.deleteAll(12L);
        assertThat(notificationService.getNotifications(12L)).isEmpty();

        sender.send(12L, message("second"));
        assertThat(notificationService.getNotifications(12L)).isEmpty();
    }

    @Test
    void 같은_기기는_마지막에_로그인한_회원의_것이_되고_기기는_10대까지_둔다() {
        subscribe(9L, "same");
        subscribe(10L, "same");
        assertThat(subscriptionRepository.findByMemberIdOrderByCreatedAtDescIdDesc(9L))
                .isEmpty();
        // 다른 회원은 이 기기의 구독을 지울 수 없다.
        subscriptionService.unsubscribe(9L, endpoint("same"));
        assertThat(subscriptionRepository.findByMemberIdOrderByCreatedAtDescIdDesc(10L))
                .hasSize(1);
        for (int index = 0; index < 12; index++) subscribe(10L, "device" + index);
        assertThat(subscriptionRepository.findByMemberIdOrderByCreatedAtDescIdDesc(10L))
                .hasSize(10)
                .noneMatch(device -> device.getEndpoint().equals(endpoint("same")));
        assertThatThrownBy(() -> subscriptionService.subscribe(
                        10L, new PushSubscriptionCommand("https://localhost/x", P256DH, AUTH)))
                .isInstanceOf(GeneralException.class);
        assertThatThrownBy(() ->
                        subscriptionService.subscribe(10L, new PushSubscriptionCommand(endpoint("x"), "short", AUTH)))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 보관_기간이_지나면_지우고_탈퇴하면_모두_지운다() {
        sender.send(11L, message("old"));
        subscribe(11L, "k");
        notificationService.changeSetting(11L, NotificationTopic.MARKETING, true);
        assertThat(notificationService.deleteExpired()).isZero();
        given(clock.now()).willReturn(NOON.plusDays(91));
        assertThat(notificationService.deleteExpired()).isEqualTo(1);

        sender.send(11L, message("new"));
        publish(new MemberWithdrawnEvent(11L));
        await(() -> count("notification") + count("notification_setting") + count("push_subscription") == 0);
    }

    private static NotificationMessage message(String key) {
        return new NotificationMessage(NotificationTopic.CLUB, "제목", "/clubs/1", key);
    }

    private static String endpoint(String name) {
        return "https://fcm.googleapis.com/fcm/send/" + name;
    }

    private void subscribe(Long memberId, String name) {
        subscriptionService.subscribe(memberId, new PushSubscriptionCommand(endpoint(name), P256DH, AUTH));
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private void publish(Object event) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> eventPublisher.publishEvent(event));
    }

    private static void settle() {
        try {
            Thread.sleep(300);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(BooleanSupplier condition) {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("시간 안에 처리되어야 한다").isLessThan(deadline);
            settle();
        }
    }
}
