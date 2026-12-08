package com.donggree.global.storage;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 이미지 저장 키: 소문자·숫자·하이픈 폴더(최대 3단계) + 서버가 만든 UUID.확장자. 예: {@code club/banners/<uuid>.webp}.
 *
 * <p>폴더 없는 키(폴더 도입 전 사진)도 그대로 읽는다. 점·역슬래시가 들어간 폴더는 받지 않아 경로 이탈과 임의 키 접근을 막는다.
 */
public final class ImageKey {

    private static final Pattern KEY = Pattern.compile("^(?:[a-z0-9-]+/){0,3}[0-9a-f-]{36}\\.(jpg|png|webp)$");
    private static final Pattern FOLDER = Pattern.compile("^(?:[a-z0-9-]+/){0,3}$");

    private ImageKey() {}

    /** 폴더(빈 값 또는 "a/b/" 형식) 아래 새 키를 만든다. */
    public static String create(String folder, String extension) {
        String prefix = folder == null ? "" : folder;
        if (!FOLDER.matcher(prefix).matches()) {
            throw new IllegalArgumentException("이미지 폴더 형식이 올바르지 않습니다: " + prefix);
        }
        return require(prefix + UUID.randomUUID() + "." + extension);
    }

    public static boolean isValid(String key) {
        return key != null && KEY.matcher(key).matches();
    }

    public static String require(String key) {
        if (!isValid(key)) {
            throw new IllegalArgumentException("이미지 저장 키 형식이 올바르지 않습니다");
        }
        return key;
    }

    /** 확장자로 정한 Content-Type. 형식이 틀리면 null. */
    public static String contentTypeOf(String key) {
        if (!isValid(key)) return null;
        if (key.endsWith(".jpg")) return "image/jpeg";
        if (key.endsWith(".png")) return "image/png";
        return "image/webp";
    }
}
