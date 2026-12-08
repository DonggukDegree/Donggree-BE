package com.donggree.global.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 이미지 공개 주소. 공개 주소(app.image.public-url) 뒤에 저장 키를 붙인다.
 *
 * <p>디스크 저장은 API 서버 경로(/api/images/), R2 저장은 버킷에 연결한 공개 도메인(https://.../)을 쓴다. 주소는 응답할 때마다 만들므로
 * 공개 주소 설정을 바꾸면 이미 올린 사진에도 바로 반영된다.
 */
@Component
public class ImageUrls {

    public static final String API_PATH = "/api/images/";

    private final String base;

    public ImageUrls(@Value("${app.image.public-url:" + API_PATH + "}") String base) {
        String value = base == null || base.isBlank() ? API_PATH : base.strip();
        this.base = value.endsWith("/") ? value : value + "/";
    }

    public String of(String key) {
        return base + key;
    }
}
