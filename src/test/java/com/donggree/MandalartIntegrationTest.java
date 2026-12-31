package com.donggree;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.BDDMockito.given;

import com.donggree.global.auth.JwtTokenProvider;
import com.donggree.mandalart.internal.domain.MandalartRepository;
import com.donggree.user.MemberProfile;
import com.donggree.user.UserLookupService;
import com.donggree.user.event.MemberWithdrawnEvent;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/** 테스트 서버와 PostgreSQL을 통해 인증 필터, API, 탈퇴 이벤트까지 이어서 검증한다. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.features.mandalart=true", "spring.jpa.show-sql=false"})
class MandalartIntegrationTest {
    @Autowired
    TestRestTemplate http;

    @Autowired
    JwtTokenProvider tokens;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    MandalartRepository repository;

    @MockitoBean
    UserLookupService members;

    private HttpHeaders headers(long id) {
        var headers = new HttpHeaders();
        headers.setBearerAuth(tokens.generateAccessToken(id, "EXTERNAL"));
        return headers;
    }

    @Test
    void 아코_프레임과_목표는_유지하고_달성_체크만_전체_해제한다() {
        final String path = "/api/mandalart/2027";
        given(members.findProfiles(List.of(73L))).willReturn(Map.of(73L, new MemberProfile(73L, "회원", null, false)));
        var goals = nCopies(8, nCopies(9, "남산 산책"));
        var checked = Map.of("theme", "ako", "font", "round", "goals", goals, "done", nCopies(64, true));
        var first = http.exchange(path, HttpMethod.PUT, new HttpEntity<>(checked, headers(73L)), JsonNode.class);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(first.getBody().at("/result/done/63").asBoolean()).isTrue();

        var reset = Map.of("version", 0, "theme", "ako", "font", "round", "goals", goals, "done", nCopies(64, false));
        var updated = http.exchange(path, HttpMethod.PUT, new HttpEntity<>(reset, headers(73L)), JsonNode.class);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        var saved = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(73L)), JsonNode.class)
                .getBody()
                .path("result");
        assertThat(saved.path("version").asLong()).isOne();
        assertThat(saved.path("theme").asText()).isEqualTo("ako");
        assertThat(saved.path("font").asText()).isEqualTo("round");
        assertThat(saved.path("goals")).isEqualTo(first.getBody().at("/result/goals"));
        assertThat(saved.path("done")).hasSize(64).allMatch(value -> value.isBoolean() && !value.asBoolean());
    }

    @Test
    void 두_회원의_비공개_기록과_탈퇴_후_재저장_차단() {
        final String path = "/api/mandalart/2027";
        for (long id : List.of(71L, 72L)) {
            given(members.findProfiles(List.of(id))).willReturn(Map.of(id, new MemberProfile(id, "회원", null, false)));
        }
        var body = Map.of(
                "theme",
                "blue",
                "font",
                "pen",
                "goals",
                nCopies(8, nCopies(9, "독서")),
                "done",
                nCopies(64, false),
                "memberId",
                72L);
        var request = new HttpEntity<>(body, headers(71L));
        var first = http.exchange(path, HttpMethod.PUT, request, JsonNode.class);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(first.getBody().at("/result/version").asLong(-1)).isZero();
        var saved = http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(71L)), JsonNode.class)
                .getBody()
                .path("result");
        assertThat(saved.at("/goals/7/8").asText()).isEqualTo("독서");
        assertThat(saved.path("font").asText()).isEqualTo("pen");
        assertThat(http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(72L)), JsonNode.class)
                        .getBody()
                        .path("result")
                        .isNull())
                .isTrue();
        assertThat(http.exchange(path, HttpMethod.PUT, request, JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        given(members.findProfiles(List.of(71L))).willReturn(Map.of());
        tx.executeWithoutResult(status -> events.publishEvent(new MemberWithdrawnEvent(71L)));
        await().atMost(Duration.ofSeconds(10)).until(() -> !repository.existsById(71L));
        assertThat(http.exchange(path, HttpMethod.PUT, request, JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(repository.existsById(71L)).isFalse();
    }
}
