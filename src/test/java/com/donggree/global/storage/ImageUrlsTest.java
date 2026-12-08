package com.donggree.global.storage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ImageUrlsTest {

    @Test
    void 공개_주소_뒤에_저장_키를_붙이고_비우면_API_경로를_쓴다() {
        assertThat(new ImageUrls("https://images.example.com").of("club/a.webp"))
                .isEqualTo("https://images.example.com/club/a.webp");
        assertThat(new ImageUrls("https://images.example.com/").of("club/a.webp"))
                .isEqualTo("https://images.example.com/club/a.webp");
        assertThat(new ImageUrls(" ").of("club/a.webp")).isEqualTo("/api/images/club/a.webp");
        assertThat(new ImageUrls(null).of("club/a.webp")).isEqualTo("/api/images/club/a.webp");
    }
}
