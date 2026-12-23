package com.donggree.notification.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.notification.internal.domain.NotificationTopic;
import com.donggree.notification.internal.presentation.dto.NotificationListResponse;
import com.donggree.notification.internal.presentation.dto.NotificationSettingRequest;
import com.donggree.notification.internal.presentation.dto.NotificationSettingsResponse;
import com.donggree.notification.internal.presentation.dto.PushKeyResponse;
import com.donggree.notification.internal.presentation.dto.PushSubscribeRequest;
import com.donggree.notification.internal.presentation.dto.PushUnsubscribeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Notification", description = "내 알림과 수신 설정. 로그인 회원 본인만 조회")
public interface NotificationApi {

    @Operation(summary = "내 알림 목록", description = "최근 알림을 최신순으로 50건까지 반환한다. 90일이 지난 알림은 지운다.")
    ApiResponse<NotificationListResponse> getNotifications(Long memberId);

    @Operation(summary = "알림 읽음", description = "남의 알림이거나 이미 읽었으면 아무것도 바꾸지 않는다.")
    ApiResponse<Void> markRead(Long memberId, Long notificationId);

    @Operation(summary = "알림 모두 읽음")
    ApiResponse<Void> markAllRead(Long memberId);

    @Operation(summary = "알림 삭제", description = "목록에서 지운다. 남의 알림이거나 이미 지웠으면 아무것도 바꾸지 않는다.")
    ApiResponse<Void> delete(Long memberId, Long notificationId);

    @Operation(summary = "알림 전체 삭제")
    ApiResponse<Void> deleteAll(Long memberId);

    @Operation(summary = "수신 설정", description = "바꾸지 않은 항목은 기본값을 반환한다. 마케팅과 미니 게임은 기본 꺼짐이다.")
    ApiResponse<NotificationSettingsResponse> getSettings(Long memberId);

    @Operation(summary = "수신 설정 변경", description = "한 항목을 켜거나 끄고 전체 설정을 반환한다.")
    ApiResponse<NotificationSettingsResponse> changeSetting(
            Long memberId, NotificationTopic topic, NotificationSettingRequest request);

    @Operation(summary = "웹 푸시 공개 키", description = "서버에 웹 푸시가 설정되지 않았으면 publicKey가 null이다.")
    ApiResponse<PushKeyResponse> getPushKey();

    @Operation(summary = "기기 알림 등록", description = "브라우저 구독 정보를 저장한다. 같은 기기를 다시 등록하면 바꿔 쓴다.")
    ApiResponse<Void> subscribe(Long memberId, PushSubscribeRequest request);

    @Operation(summary = "기기 알림 해제", description = "로그아웃하거나 이 기기에서 알림을 끌 때 부른다.")
    ApiResponse<Void> unsubscribe(Long memberId, PushUnsubscribeRequest request);
}
