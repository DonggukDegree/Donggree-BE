package com.donggree.fence.internal.infrastructure;

import com.donggree.fence.internal.application.FenceTicket;
import com.donggree.fence.internal.application.FenceTicketCodec;
import com.donggree.fence.internal.domain.FenceGrid;
import com.donggree.fence.internal.domain.FencePuzzle;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 판 토큰을 AES-256-GCM으로 암호화한다. 정답이 보이지 않고, 한 바이트라도 바뀌면 해석에 실패한다.
 *
 * <p>키는 별도 비밀값이 없으면 JWT 비밀값에서 용도 이름으로 HMAC 파생해 다른 용도의 키와 섞이지 않게 한다.
 * 형식: base64url(IV 12바이트 + 암호문·인증 태그). 평문은 버전·크기·발급 시각·판 ID·숫자·정답 비트다.
 */
@Component
public class AesFenceTicketCodec implements FenceTicketCodec {
    private static final byte VERSION = 1;
    private static final int IV_BYTES = 12;
    private static final byte[] PURPOSE = "donggree-fence-ticket-v1".getBytes(StandardCharsets.UTF_8);

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public AesFenceTicketCodec(@Value("${app.fence.ticket-secret:${app.jwt.secret}}") String secret) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            this.key = new SecretKeySpec(mac.doFinal(PURPOSE), "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("판 토큰 키를 만들 수 없습니다.", e);
        }
    }

    @Override
    public String encode(FenceTicket ticket) {
        var puzzle = ticket.puzzle();
        int[] clues = puzzle.clues();
        boolean[] solution = puzzle.solution();
        var plain = ByteBuffer.allocate(1 + 1 + 8 + 16 + clues.length + (solution.length + 7) / 8);
        plain.put(VERSION).put((byte) puzzle.size()).putLong(ticket.issuedAt().toEpochMilli());
        plain.putLong(ticket.puzzleId().getMostSignificantBits())
                .putLong(ticket.puzzleId().getLeastSignificantBits());
        for (int clue : clues) plain.put((byte) (clue + 1));
        byte[] bits = new byte[(solution.length + 7) / 8];
        for (int e = 0; e < solution.length; e++) if (solution[e]) bits[e / 8] |= (byte) (1 << (e % 8));
        plain.put(bits);
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(plain.array());
            byte[] out = ByteBuffer.allocate(IV_BYTES + sealed.length)
                    .put(iv)
                    .put(sealed)
                    .array();
            return Base64.getUrlEncoder().withoutPadding().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("판 토큰을 만들 수 없습니다.", e);
        }
    }

    @Override
    public Optional<FenceTicket> decode(String token) {
        try {
            byte[] raw = Base64.getUrlDecoder().decode(token);
            if (raw.length <= IV_BYTES) return Optional.empty();
            byte[] iv = java.util.Arrays.copyOf(raw, IV_BYTES);
            byte[] plain = cipher(Cipher.DECRYPT_MODE, iv).doFinal(raw, IV_BYTES, raw.length - IV_BYTES);
            var in = ByteBuffer.wrap(plain);
            if (in.get() != VERSION) return Optional.empty();
            int size = in.get();
            if (!FenceGrid.SIZES.contains(size)) return Optional.empty();
            var grid = new FenceGrid(size);
            var issuedAt = Instant.ofEpochMilli(in.getLong());
            var puzzleId = new UUID(in.getLong(), in.getLong());
            int[] clues = new int[grid.cellCount()];
            for (int i = 0; i < clues.length; i++) clues[i] = in.get() - 1;
            byte[] bits = new byte[(grid.edgeCount() + 7) / 8];
            in.get(bits);
            if (in.hasRemaining()) return Optional.empty();
            boolean[] solution = new boolean[grid.edgeCount()];
            for (int e = 0; e < solution.length; e++) solution[e] = (bits[e / 8] & (1 << (e % 8))) != 0;
            return Optional.of(new FenceTicket(puzzleId, issuedAt, new FencePuzzle(size, clues, solution)));
        } catch (GeneralSecurityException | RuntimeException e) {
            // 위·변조, 잘린 토큰, 다른 키로 만든 토큰은 모두 해석 실패로 처리한다.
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
