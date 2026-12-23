package com.donggree.commute.internal.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param key 서울 열린데이터광장 인증키(비밀값). 비우면 공식 데이터를 조회하지 않고 제보만 보여준다 */
@ConfigurationProperties(prefix = "app.seoul-open-api")
public record SeoulOpenApiProperties(String key) {

    public boolean enabled() {
        return key != null && !key.isBlank();
    }
}
