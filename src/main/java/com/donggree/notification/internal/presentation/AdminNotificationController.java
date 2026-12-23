package com.donggree.notification.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.notification.internal.application.AdminNotificationService;
import com.donggree.notification.internal.presentation.dto.AdminNotificationSendRequest;
import com.donggree.notification.internal.presentation.dto.AdminNotificationSendResponse;
import com.donggree.notification.internal.presentation.swagger.AdminNotificationApi;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 알림 발송. 되돌릴 수 없는 전체 발송이라 전체 관리자만 쓴다. */
@RestController
@ConditionalOnProperty(prefix = "app.features", name = "notification", havingValue = "true")
@RequestMapping("/api/admin/notifications")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminNotificationController implements AdminNotificationApi {

    private final AdminNotificationService adminNotificationService;

    @Override
    @PostMapping
    public ApiResponse<AdminNotificationSendResponse> send(@Valid @RequestBody AdminNotificationSendRequest request) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                new AdminNotificationSendResponse(adminNotificationService.send(request.toCommand())));
    }
}
