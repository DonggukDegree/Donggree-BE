package com.donggree.notification.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** 값은 RFC 8291 5절의 예시다. */
class WebPushCryptoTest {

    static final String SERVER_PUBLIC =
            "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    static final String SERVER_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    static final String DEVICE_PUBLIC =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";

    @Test
    void 표준_문서의_예시와_같은_본문을_만든다() throws Exception {
        var keys = new KeyPair(
                WebPushCrypto.publicKey(WebPushCrypto.decode(SERVER_PUBLIC)),
                WebPushCrypto.privateKey(WebPushCrypto.decode(SERVER_PRIVATE)));

        byte[] body = WebPushCrypto.encrypt(
                "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.US_ASCII),
                WebPushCrypto.decode(DEVICE_PUBLIC),
                WebPushCrypto.decode(AUTH),
                keys,
                WebPushCrypto.decode("DGv6ra1nlYgDCS1FRnbzlw"));

        assertThat(Base64.getUrlEncoder().withoutPadding().encodeToString(body))
                .isEqualTo("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml"
                        + "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT"
                        + "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void 서버_증명은_푸시_서버_주소와_만료를_담고_공개_키로_검증된다() throws Exception {
        String value = WebPushCrypto.authorization(
                URI.create("https://web.push.apple.com/abc"),
                "https://donggree.site",
                SERVER_PUBLIC,
                WebPushCrypto.privateKey(WebPushCrypto.decode(SERVER_PRIVATE)),
                Instant.ofEpochSecond(1_800_000_000));

        assertThat(value).startsWith("vapid t=").endsWith(", k=" + SERVER_PUBLIC);
        String[] token =
                value.substring("vapid t=".length(), value.indexOf(",")).split("\\.");
        assertThat(new String(Base64.getUrlDecoder().decode(token[1]), StandardCharsets.UTF_8))
                .isEqualTo("{\"aud\":\"https://web.push.apple.com\",\"exp\":1800000000,"
                        + "\"sub\":\"https://donggree.site\"}");
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initVerify(WebPushCrypto.publicKey(WebPushCrypto.decode(SERVER_PUBLIC)));
        signature.update((token[0] + "." + token[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(signature.verify(Base64.getUrlDecoder().decode(token[2]))).isTrue();
    }
}
