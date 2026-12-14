package com.donggree.global.storage.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiskImageStorageTest {

    private static final String NAME = "3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp";

    @TempDir
    Path dir;

    @Test
    void 저장_조회_삭제하고_서버가_만든_이름_형식만_받는다() {
        DiskImageStorage storage = new DiskImageStorage(dir.resolve("images").toString());

        storage.save(NAME, "image/webp", new byte[] {1, 2, 3});

        assertThat(storage.load(NAME)).hasValue(new byte[] {1, 2, 3});
        storage.delete(NAME);
        assertThat(storage.load(NAME)).isEmpty();
        assertThat(storage.load("../../etc/passwd")).isEmpty();
        assertThat(storage.load("../" + NAME)).isEmpty();
        assertThatThrownBy(() -> storage.save("../evil.webp", "image/webp", new byte[] {1}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 잘못된_저장_키는_루트_밖의_파일을_읽거나_수정하지_못한다() throws Exception {
        DiskImageStorage storage = new DiskImageStorage(dir.resolve("images").toString());
        Path outside = Files.write(dir.resolve(NAME), new byte[] {4});
        String invalidKey = "../" + NAME;

        assertThat(storage.load(invalidKey)).isEmpty();
        storage.delete(invalidKey);
        assertThatThrownBy(() -> storage.save(invalidKey, "image/webp", new byte[] {9}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Files.readAllBytes(outside)).containsExactly((byte) 4);
    }

    @Test
    void 폴더가_붙은_키는_하위_디렉터리에_저장한다() {
        DiskImageStorage storage = new DiskImageStorage(dir.resolve("images").toString());
        String key = "club/banners/" + NAME;

        storage.save(key, "image/webp", new byte[] {4});

        assertThat(dir.resolve("images/club/banners/" + NAME)).exists();
        assertThat(storage.load(key)).hasValue(new byte[] {4});
        storage.delete(key);
        assertThat(storage.load(key)).isEmpty();
    }
}
