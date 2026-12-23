package com.donggree.user;

import java.util.Arrays;

/**
 * 학생이 고를 수 있는 프로필 캐릭터. 성장 단계(1~4)마다 셋이고 먼저 적은 것이 그 단계의 기본값이다.
 * 교직원과 외부인은 고르지 않고 화면이 회원 유형별 그림을 쓴다. 화면의 순서와 같아야 한다(FE constants/profileCharacters.ts).
 */
public enum ProfileCharacter {
    SCHOOL(1),
    PARTY(1),
    MUSIC(1),
    LOVE(2),
    SALUTE(2),
    PHOTO(2),
    LAPTOP(3),
    STUDY(3),
    COFFEE(3),
    GRADUATE(4),
    JOBS(4),
    LOUNGE(4);

    private final int growthStage;

    ProfileCharacter(int growthStage) {
        this.growthStage = growthStage;
    }

    /**
     * 지금 성장 단계에서 보여줄 캐릭터. 고르지 않았거나 다른 단계에서 고른 것이면 지금 단계의 기본값이다.
     *
     * @param chosen 회원이 고른 캐릭터. 고르지 않았으면 null
     */
    public static ProfileCharacter of(int growthStage, ProfileCharacter chosen) {
        if (chosen != null && chosen.growthStage == growthStage) {
            return chosen;
        }
        return Arrays.stream(values())
                .filter(character -> character.growthStage == growthStage)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("성장 단계는 1~4여야 합니다."));
    }
}
