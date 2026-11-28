package com.donggree.fence.internal.presentation;

import com.donggree.fence.internal.application.*;
import com.donggree.fence.internal.presentation.dto.*;
import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 판 발급·힌트는 비회원도 쓸 수 있고, 완성 기록·통계는 로그인 회원만 쌓인다. */
@RestController
@RequestMapping("/api/games/fence")
@RequiredArgsConstructor
public class FenceController {
    private final FencePuzzleService puzzles;
    private final FenceCommandService commands;
    private final FenceQueryService queries;

    @PostMapping("/puzzles")
    public ApiResponse<FencePuzzleResponse> issue(@Valid @RequestBody FencePuzzleRequest request) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, FencePuzzleResponse.from(puzzles.issue(request.size())));
    }

    @PostMapping("/hints")
    public ApiResponse<FenceHintResponse> hint(@Valid @RequestBody FenceHintRequest request) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, FenceHintResponse.from(puzzles.hint(request.toCommand())));
    }

    @PostMapping("/completions")
    public ApiResponse<FenceCompletionResponse> complete(
            @LoginMemberId Long memberId, @Valid @RequestBody FenceCompletionRequest request) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, FenceCompletionResponse.from(commands.complete(memberId, request.toCommand())));
    }

    @GetMapping("/statistics")
    public ApiResponse<FenceStatisticsResponse> statistics(@LoginMemberId Long memberId) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, FenceStatisticsResponse.from(queries.statistics(memberId)));
    }
}
