package com.donggree.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProfileCharacterTest {

    @ParameterizedTest
    @CsvSource({"1, SCHOOL", "2, LOVE", "3, LAPTOP", "4, GRADUATE"})
    void 고르지_않으면_단계의_첫_캐릭터다(int stage, ProfileCharacter expected) {
        assertThat(ProfileCharacter.of(stage, null)).isEqualTo(expected);
    }

    @Test
    void 지금_단계에서_고른_것만_쓰고_단계가_오르면_새_단계의_기본값으로_바뀐다() {
        assertThat(ProfileCharacter.of(1, ProfileCharacter.MUSIC)).isEqualTo(ProfileCharacter.MUSIC);
        assertThat(ProfileCharacter.of(2, ProfileCharacter.MUSIC)).isEqualTo(ProfileCharacter.LOVE);
    }
}
