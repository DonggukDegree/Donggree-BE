package com.donggree.fence.internal.infrastructure;

import static org.assertj.core.api.Assertions.*;

import com.donggree.fence.internal.application.FenceTicket;
import com.donggree.fence.internal.domain.FenceGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.SplittableRandom;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AesFenceTicketCodecTest {
    final AesFenceTicketCodec codec =
            new AesFenceTicketCodec("donggree-test-jwt-secret-key-must-be-at-least-256-bits-long");

    FenceTicket ticket(int size) {
        return new FenceTicket(
                UUID.randomUUID(),
                Instant.parse("2026-11-28T12:00:00.123Z"),
                new FenceGenerator().generate(size, new SplittableRandom(size)));
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 7, 10})
    void 토큰을_풀면_발급한_판이_그대로_나온다(int size) {
        var ticket = ticket(size);
        assertThat(codec.decode(codec.encode(ticket))).contains(ticket);
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 10})
    void 토큰에는_정답이_보이지_않고_한_글자라도_바뀌면_풀리지_않는다(int size) {
        var ticket = ticket(size);
        String token = codec.encode(ticket);
        assertThat(codec.encode(ticket)).as("같은 판도 매번 다른 토큰").isNotEqualTo(token);
        byte[] raw = Base64.getUrlDecoder().decode(token);
        for (int i = 0; i < raw.length; i += 7) {
            byte[] changed = raw.clone();
            changed[i] ^= 1;
            assertThat(codec.decode(Base64.getUrlEncoder().withoutPadding().encodeToString(changed)))
                    .isEmpty();
        }
        assertThat(codec.decode(token.substring(0, token.length() - 4))).isEmpty();
        assertThat(codec.decode("not-a-token!")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {7})
    void 다른_키로_만든_토큰은_풀리지_않는다(int size) {
        var other = new AesFenceTicketCodec("another-secret-key-that-is-long-enough-for-tests-0000");
        assertThat(codec.decode(other.encode(ticket(size)))).isEmpty();
    }
}
