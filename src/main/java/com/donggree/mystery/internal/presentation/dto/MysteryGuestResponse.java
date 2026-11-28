package com.donggree.mystery.internal.presentation.dto;

import com.donggree.mystery.internal.application.readmodel.MysteryGuestReadModel;

/** @param progressToken 다음 요청에 그대로 보낼 암호화된 진행. 서버는 비회원 진행을 저장하지 않는다. */
public record MysteryGuestResponse(MysteryTodayResponse today, String progressToken) {
    public static MysteryGuestResponse from(MysteryGuestReadModel model) {
        return new MysteryGuestResponse(MysteryTodayResponse.from(model.today()), model.progressToken());
    }
}
