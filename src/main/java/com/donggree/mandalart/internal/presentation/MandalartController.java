package com.donggree.mandalart.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralErrorCode;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.mandalart.internal.application.MandalartCommandService;
import com.donggree.mandalart.internal.application.MandalartQueryService;
import com.donggree.mandalart.internal.presentation.dto.MandalartRequest;
import com.donggree.mandalart.internal.presentation.dto.MandalartResponse;
import com.donggree.user.UserLookupService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mandalart/2027")
@ConditionalOnProperty(prefix = "app.features", name = "mandalart", havingValue = "true")
@RequiredArgsConstructor
public class MandalartController {
    private final MandalartQueryService query;
    private final MandalartCommandService command;
    private final UserLookupService members;

    // 탈퇴 이벤트 처리 뒤에도 아직 만료되지 않은 액세스 토큰으로 계획을 다시 만들 수 없게 한다.
    private void requireMember(Long id) {
        if (!members.findProfiles(List.of(id)).containsKey(id))
            throw new GeneralException(GeneralErrorCode.UNAUTHORIZED);
    }

    @GetMapping
    public ApiResponse<MandalartResponse> get(@LoginMemberId Long memberId) {
        requireMember(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                query.find(memberId).map(MandalartResponse::from).orElse(null));
    }

    @PutMapping
    public ApiResponse<MandalartResponse> save(
            @LoginMemberId Long memberId, @Valid @RequestBody MandalartRequest request) {
        requireMember(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, MandalartResponse.from(command.save(memberId, request.toCommand())));
    }
}
