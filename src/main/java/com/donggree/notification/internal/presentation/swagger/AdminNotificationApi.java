package com.donggree.notification.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.notification.internal.presentation.dto.AdminNotificationSendRequest;
import com.donggree.notification.internal.presentation.dto.AdminNotificationSendResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Admin · Notification", description = "관리자 알림 발송")
public interface AdminNotificationApi {

    @Operation(
            summary = "알림 발송",
            description = "기기 알림을 허용하고 그 종류를 켠 회원에게 보낸다. 같은 날 같은 내용은 한 번만 보낸다. 마케팅은 문구 앞에 (광고)를 붙인다.")
    ApiResponse<AdminNotificationSendResponse> send(AdminNotificationSendRequest request);
}
