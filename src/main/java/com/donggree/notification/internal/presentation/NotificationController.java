package com.donggree.notification.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.notification.internal.application.NotificationService;
import com.donggree.notification.internal.application.PushSubscriptionService;
import com.donggree.notification.internal.domain.NotificationTopic;
import com.donggree.notification.internal.presentation.dto.NotificationListResponse;
import com.donggree.notification.internal.presentation.dto.NotificationSettingRequest;
import com.donggree.notification.internal.presentation.dto.NotificationSettingsResponse;
import com.donggree.notification.internal.presentation.dto.PushKeyResponse;
import com.donggree.notification.internal.presentation.dto.PushSubscribeRequest;
import com.donggree.notification.internal.presentation.dto.PushUnsubscribeRequest;
import com.donggree.notification.internal.presentation.swagger.NotificationApi;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 내 알림, 수신 설정, 기기 구독 API. 로그인 필요. 출시 전에는 기능 플래그(app.features.notification)를 켠 곳에서만 열린다. */
@RestController
@ConditionalOnProperty(prefix = "app.features", name = "notification", havingValue = "true")
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController implements NotificationApi {

    private final NotificationService notificationService;
    private final PushSubscriptionService subscriptionService;

    @Override
    @GetMapping
    public ApiResponse<NotificationListResponse> getNotifications(@LoginMemberId Long memberId) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, NotificationListResponse.from(notificationService.getNotifications(memberId)));
    }

    @Override
    @PostMapping("/{notificationId}/read")
    public ApiResponse<Void> markRead(@LoginMemberId Long memberId, @PathVariable Long notificationId) {
        notificationService.markRead(memberId, notificationId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Override
    @PostMapping("/read")
    public ApiResponse<Void> markAllRead(@LoginMemberId Long memberId) {
        notificationService.markAllRead(memberId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Override
    @DeleteMapping("/{notificationId}")
    public ApiResponse<Void> delete(@LoginMemberId Long memberId, @PathVariable Long notificationId) {
        notificationService.delete(memberId, notificationId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Override
    @DeleteMapping
    public ApiResponse<Void> deleteAll(@LoginMemberId Long memberId) {
        notificationService.deleteAll(memberId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Override
    @GetMapping("/settings")
    public ApiResponse<NotificationSettingsResponse> getSettings(@LoginMemberId Long memberId) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, new NotificationSettingsResponse(notificationService.getSettings(memberId)));
    }

    @Override
    @PutMapping("/settings/{topic}")
    public ApiResponse<NotificationSettingsResponse> changeSetting(
            @LoginMemberId Long memberId,
            @PathVariable NotificationTopic topic,
            @Valid @RequestBody NotificationSettingRequest request) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                new NotificationSettingsResponse(notificationService.changeSetting(memberId, topic, request.on())));
    }

    @Override
    @GetMapping("/push-key")
    public ApiResponse<PushKeyResponse> getPushKey() {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, new PushKeyResponse(subscriptionService.getPublicKey()));
    }

    @Override
    @PutMapping("/subscriptions")
    public ApiResponse<Void> subscribe(@LoginMemberId Long memberId, @Valid @RequestBody PushSubscribeRequest request) {
        subscriptionService.subscribe(memberId, request.toCommand());
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Override
    @DeleteMapping("/subscriptions")
    public ApiResponse<Void> unsubscribe(
            @LoginMemberId Long memberId, @Valid @RequestBody PushUnsubscribeRequest request) {
        subscriptionService.unsubscribe(memberId, request.endpoint());
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }
}
