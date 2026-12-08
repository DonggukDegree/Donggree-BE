package com.donggree.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ImageKeyTest {

    private static final String UUID_NAME = "3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp";

    @Test
    void 폴더_아래_UUID_이름으로_키를_만든다() {
        assertThat(ImageKey.create("club/banners/", "webp")).matches("club/banners/[0-9a-f-]{36}\\.webp");
        assertThat(ImageKey.create("", "png")).matches("[0-9a-f-]{36}\\.png");
        assertThatThrownBy(() -> ImageKey.create("../", "webp")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImageKey.create("Club/", "webp")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImageKey.create("club", "webp")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 폴더_없는_이전_키와_폴더_키만_받고_경로_이탈은_막는다() {
        assertThat(ImageKey.isValid(UUID_NAME)).isTrue();
        assertThat(ImageKey.isValid("club/" + UUID_NAME)).isTrue();
        assertThat(ImageKey.isValid("map/places/a/" + UUID_NAME)).isTrue();
        assertThat(ImageKey.isValid("a/b/c/d/" + UUID_NAME)).isFalse();
        assertThat(ImageKey.isValid("../" + UUID_NAME)).isFalse();
        assertThat(ImageKey.isValid("club/../" + UUID_NAME)).isFalse();
        assertThat(ImageKey.isValid("/club/" + UUID_NAME)).isFalse();
        assertThat(ImageKey.isValid("club//" + UUID_NAME)).isFalse();
        assertThat(ImageKey.isValid("club/evil.webp")).isFalse();
        assertThat(ImageKey.isValid(null)).isFalse();
    }

    @Test
    void 확장자로_형식을_정한다() {
        assertThat(ImageKey.contentTypeOf("club/" + UUID_NAME)).isEqualTo("image/webp");
        assertThat(ImageKey.contentTypeOf(UUID_NAME.replace(".webp", ".jpg"))).isEqualTo("image/jpeg");
        assertThat(ImageKey.contentTypeOf(UUID_NAME.replace(".webp", ".png"))).isEqualTo("image/png");
        assertThat(ImageKey.contentTypeOf("evil.webp")).isNull();
    }
}
