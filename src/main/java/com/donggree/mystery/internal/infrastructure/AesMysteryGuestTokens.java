package com.donggree.mystery.internal.infrastructure;

import com.donggree.mystery.internal.application.MysteryGuestTokens;
import com.donggree.mystery.internal.domain.MysteryGuestProgress;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 비회원 진행을 AES-256-GCM으로 암호화한 토큰. 남은 후보·단서가 보이지 않고, 바뀐 토큰은 해석에 실패한다.
 *
 * <p>키는 별도 비밀값이 없으면 JWT 비밀값에서 용도 이름으로 HMAC 파생해 다른 용도의 키와 섞이지 않게 한다.
 * 형식: base64url(IV 12바이트 + 진행 JSON 암호문·인증 태그).
 */
@Component
public class AesMysteryGuestTokens implements MysteryGuestTokens {
    private static final int IV_BYTES = 12;
    private static final byte[] PURPOSE = "donggree-mystery-guest-v1".getBytes(StandardCharsets.UTF_8);

    private final SecretKeySpec key;
    private final ObjectMapper mapper;
    private final SecureRandom random = new SecureRandom();

    public AesMysteryGuestTokens(
            @Value("${app.mystery.guest-secret:${app.jwt.secret}}") String secret, ObjectMapper mapper) {
        this.mapper = mapper;
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            this.key = new SecretKeySpec(mac.doFinal(PURPOSE), "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("비회원 진행 토큰 키를 만들 수 없습니다.", e);
        }
    }

    @Override
    public String seal(MysteryGuestProgress progress) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(mapper.writeValueAsBytes(progress));
            byte[] out = ByteBuffer.allocate(IV_BYTES + sealed.length)
                    .put(iv)
                    .put(sealed)
                    .array();
            return Base64.getUrlEncoder().withoutPadding().encodeToString(out);
        } catch (GeneralSecurityException | java.io.IOException e) {
            throw new IllegalStateException("비회원 진행 토큰을 만들 수 없습니다.", e);
        }
    }

    @Override
    public Optional<MysteryGuestProgress> open(String token) {
        try {
            byte[] raw = Base64.getUrlDecoder().decode(token);
            if (raw.length <= IV_BYTES) return Optional.empty();
            byte[] plain = cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(raw, IV_BYTES))
                    .doFinal(raw, IV_BYTES, raw.length - IV_BYTES);
            var progress = mapper.readValue(plain, MysteryGuestProgress.class);
            if (progress.gameDate() == null || progress.status() == null || progress.session() == null)
                return Optional.empty();
            return Optional.of(progress);
        } catch (GeneralSecurityException | java.io.IOException | RuntimeException e) {
            // 위·변조, 잘린 토큰, 다른 키로 만든 토큰은 해석하지 않고 새 진행으로 본다.
            return Optional.empty();
        }
    }

    private Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(128, iv));
        cipher.updateAAD(PURPOSE);
        return cipher;
    }
}
