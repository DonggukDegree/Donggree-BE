package com.donggree.global.storage.internal;

import com.donggree.global.storage.ImageKey;
import com.donggree.global.storage.ImageStorage;
import com.donggree.global.storage.ImageUrls;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 디스크 저장 이미지 내려주기(로그인 없이 공개). R2는 버킷에 연결한 공개 도메인이 직접 내려주므로 이 경로를 쓰지 않는다.
 * 키에 UUID가 들어가 바뀌지 않으므로 오래 캐시한다.
 */
@RestController
@RequiredArgsConstructor
public class ImageController {

    private final ImageStorage storage;

    @GetMapping(ImageUrls.API_PATH + "**")
    public ResponseEntity<byte[]> download(HttpServletRequest request) {
        String key = request.getRequestURI().substring(request.getContextPath().length() + ImageUrls.API_PATH.length());
        if (!ImageKey.isValid(key)) return ResponseEntity.notFound().build();
        return storage.load(key)
                .map(bytes -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(ImageKey.contentTypeOf(key)))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30))
                                .cachePublic()
                                .immutable())
                        .header("X-Content-Type-Options", "nosniff")
                        .body(bytes))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
