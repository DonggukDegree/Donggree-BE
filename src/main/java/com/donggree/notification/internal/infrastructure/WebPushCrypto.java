package com.donggree.notification.internal.infrastructure;

import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** 웹 푸시 표준 암호화. 본문은 RFC 8291(aes128gcm), 서버 증명은 RFC 8292(VAPID, ES256)를 따른다. */
final class WebPushCrypto {

    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int RECORD_SIZE = 4096;
    private static final int POINT_LENGTH = 65;

    private WebPushCrypto() {}

    /** 기기의 키로만 풀 수 있는 본문을 만든다. 보낼 때마다 새 키와 salt를 쓴다. */
    static byte[] encrypt(byte[] plain, String p256dh, String auth) throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair serverKeys = generator.generateKeyPair();
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return encrypt(plain, decode(p256dh), decode(auth), serverKeys, salt);
    }

    static byte[] encrypt(byte[] plain, byte[] devicePublic, byte[] auth, KeyPair serverKeys, byte[] salt)
            throws GeneralSecurityException {
        byte[] serverPublic = encodePoint((ECPublicKey) serverKeys.getPublic());
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(serverKeys.getPrivate());
        agreement.doPhase(publicKey(devicePublic), true);

        byte[] info = concat("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), devicePublic, serverPublic);
        byte[] secret = expand(hmac(auth, agreement.generateSecret()), info, 32);
        byte[] pseudoRandomKey = hmac(salt, secret);
        byte[] key = expand(pseudoRandomKey, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = expand(pseudoRandomKey, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        // 마지막 조각이라는 표시(0x02)를 붙인다.
        byte[] body = cipher.doFinal(concat(plain, new byte[] {2}));
        return ByteBuffer.allocate(16 + 4 + 1 + POINT_LENGTH + body.length)
                .put(salt)
                .putInt(RECORD_SIZE)
                .put((byte) POINT_LENGTH)
                .put(serverPublic)
                .put(body)
                .array();
    }

    /** 푸시 서버에 보내는 Authorization 헤더 값. */
    static String authorization(
            URI endpoint, String subject, String publicKey, PrivateKey privateKey, Instant expiresAt)
            throws GeneralSecurityException {
        String header = encode("{\"typ\":\"JWT\",\"alg\":\"ES256\"}");
        String payload = encode("{\"aud\":\"https://" + endpoint.getHost() + "\",\"exp\":" + expiresAt.getEpochSecond()
                + ",\"sub\":\"" + subject + "\"}");
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initSign(privateKey);
        signature.update((header + "." + payload).getBytes(StandardCharsets.US_ASCII));
        return "vapid t=" + header + "." + payload + "." + BASE64.encodeToString(signature.sign()) + ", k=" + publicKey;
    }

    static PrivateKey privateKey(byte[] value) throws GeneralSecurityException {
        return KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, value), curve()));
    }

    static ECPublicKey publicKey(byte[] point) throws GeneralSecurityException {
        if (point.length != POINT_LENGTH || point[0] != 4) {
            throw new GeneralSecurityException("P-256 공개 키 형식이 아닙니다");
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(point, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(point, 33, POINT_LENGTH));
        return (ECPublicKey)
                KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), curve()));
    }

    static byte[] decode(String base64Url) {
        return Base64.getUrlDecoder().decode(base64Url);
    }

    private static ECParameterSpec curve() throws GeneralSecurityException {
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        return parameters.getParameterSpec(ECParameterSpec.class);
    }

    private static byte[] encodePoint(ECPublicKey key) {
        byte[] point = new byte[POINT_LENGTH];
        point[0] = 4;
        copyUnsigned(key.getW().getAffineX(), point, 1);
        copyUnsigned(key.getW().getAffineY(), point, 33);
        return point;
    }

    private static void copyUnsigned(BigInteger value, byte[] target, int offset) {
        byte[] bytes = value.toByteArray();
        int skip = Math.max(0, bytes.length - 32);
        int length = bytes.length - skip;
        System.arraycopy(bytes, skip, target, offset + 32 - length, length);
    }

    private static byte[] expand(byte[] key, byte[] info, int length) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(key, concat(info, new byte[] {1})), length);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] concat(byte[]... parts) {
        ByteBuffer buffer = ByteBuffer.allocate(
                Arrays.stream(parts).mapToInt(part -> part.length).sum());
        for (byte[] part : parts) buffer.put(part);
        return buffer.array();
    }

    private static String encode(String json) {
        return BASE64.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
