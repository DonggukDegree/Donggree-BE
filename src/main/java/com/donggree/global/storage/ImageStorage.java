package com.donggree.global.storage;

import java.util.Optional;

/**
 * 이미지 파일 저장소. app.image.storage로 디스크(기본)와 Cloudflare R2 중 하나를 쓴다.
 *
 * <p>키는 {@link ImageKey} 형식(폴더/UUID.확장자)만 받는다. 형식이 틀린 키는 저장 시 예외, 조회·삭제 시 없는 것으로 본다.
 */
public interface ImageStorage {

    void save(String key, String contentType, byte[] bytes);

    Optional<byte[]> load(String key);

    /** 없으면 아무것도 하지 않는다. */
    void delete(String key);
}
