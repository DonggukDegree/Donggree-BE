package com.donggree.global.storage.internal;

import com.donggree.global.storage.ImageKey;
import com.donggree.global.storage.ImageStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 이미지 파일을 디스크(Docker 볼륨)에 저장한다(기본 저장소). 키의 폴더는 하위 디렉터리가 되며, {@link ImageKey} 형식만 받아 경로 밖으로 나가지 않게 한다. */
@Component
@ConditionalOnProperty(name = "app.image.storage", havingValue = "disk", matchIfMissing = true)
public class DiskImageStorage implements ImageStorage {

    private final Path root;

    public DiskImageStorage(@Value("${app.image.dir:./data/images}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    @Override
    public void save(String key, String contentType, byte[] bytes) {
        try {
            Path path = resolve(key);
            Files.createDirectories(path.getParent());
            Files.write(path, bytes);
        } catch (IOException exception) {
            throw ImageStorageErrorCode.failure("save", exception);
        }
    }

    @Override
    public Optional<byte[]> load(String key) {
        if (!ImageKey.isValid(key)) return Optional.empty();
        Path path = resolve(key);
        if (!Files.isRegularFile(path)) return Optional.empty();
        try {
            return Optional.of(Files.readAllBytes(path));
        } catch (IOException exception) {
            throw ImageStorageErrorCode.failure("load", exception);
        }
    }

    @Override
    public void delete(String key) {
        if (!ImageKey.isValid(key)) return;
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException exception) {
            throw ImageStorageErrorCode.failure("delete", exception);
        }
    }

    private Path resolve(String key) {
        Path path = root.resolve(ImageKey.require(key)).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("이미지 저장 키 형식이 올바르지 않습니다");
        }
        return path;
    }
}
