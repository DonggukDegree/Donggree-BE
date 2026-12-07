package com.donggree.global.storage.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.global.storage.ImageStorage;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ImageStorageSelectionTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(DiskImageStorage.class, R2ImageStorage.class);

    @Test
    void 설정이_없으면_디스크를_쓴다() {
        runner.run(context -> assertThat(context.getBean(ImageStorage.class)).isInstanceOf(DiskImageStorage.class));
    }

    @Test
    void r2를_고르면_R2를_쓰고_필수_설정이_비면_시작하지_않는다() {
        runner.withPropertyValues(
                        "app.image.storage=r2",
                        "app.image.r2.endpoint=https://account.r2.cloudflarestorage.com",
                        "app.image.r2.bucket=donggree-images",
                        "app.image.r2.access-key-id=id",
                        "app.image.r2.secret-access-key=secret")
                .run(context -> assertThat(context.getBean(ImageStorage.class)).isInstanceOf(R2ImageStorage.class));
        runner.withPropertyValues("app.image.storage=r2")
                .run(context -> assertThat(context).hasFailed());
    }
}
