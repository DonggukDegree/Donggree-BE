package com.donggree.campus.internal.infrastructure;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 공개 화면을 읽는 공용 요청. 정해진 주소로만 보내고 오래 기다리지 않는다. */
@Component
public class CampusHttp {

    private static final Duration TIMEOUT = Duration.ofSeconds(7);
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private final RestClient restClient;

    @Autowired
    public CampusHttp(RestClient.Builder builder) {
        this(builder.requestFactory(requestFactory())
                .defaultHeader(HttpHeaders.USER_AGENT, "Mozilla/5.0 (compatible; campus-reader)")
                .build());
    }

    /** 테스트에서 가짜 서버에 묶은 클라이언트를 넣는다. */
    CampusHttp(RestClient restClient) {
        this.restClient = restClient;
    }

    byte[] get(String url, Object... variables) {
        byte[] body = restClient.get().uri(url, variables).retrieve().body(byte[].class);
        if (body == null || body.length == 0 || body.length > MAX_BYTES) {
            throw new IllegalStateException("응답 크기가 올바르지 않습니다.");
        }
        return body;
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }
}
