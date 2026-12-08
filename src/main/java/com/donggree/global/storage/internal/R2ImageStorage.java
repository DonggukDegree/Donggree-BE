package com.donggree.global.storage.internal;

import com.donggree.global.logging.RequestDiagnostics;
import com.donggree.global.storage.ImageKey;
import com.donggree.global.storage.ImageStorage;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * 이미지 파일을 Cloudflare R2(S3 호환 API)에 저장한다. 키는 용도별 폴더가 붙은 저장 키(예: club/banners/UUID.webp) 그대로 쓴다.
 *
 * <p>화면은 버킷에 연결한 공개 도메인(app.image.public-url)에서 사진을 직접 받는다. 저장 이름이 바뀌지 않으므로 1년 immutable 캐시를 객체에
 * 붙인다. R2는 AWS SDK 기본 체크섬 헤더 일부를 지원하지 않아 필요한 요청에만 계산한다.
 *
 * <p>R2 거절·연결 실패는 IMAGE503_1로 감싸 응답하고, 원인(상태·R2 오류 코드·요청 ID)은 진단 로그 aws_* 필드에 남는다.
 */
@Component
@ConditionalOnProperty(name = "app.image.storage", havingValue = "r2")
public class R2ImageStorage implements ImageStorage {

    static final String CACHE_CONTROL = "public, max-age=31536000, immutable";
    private static final Logger LOG = LoggerFactory.getLogger(R2ImageStorage.class);

    private final S3Client client;
    private final String bucket;

    @Autowired
    public R2ImageStorage(
            @Value("${app.image.r2.endpoint:}") String endpoint,
            @Value("${app.image.r2.bucket:}") String bucket,
            @Value("${app.image.r2.access-key-id:}") String accessKeyId,
            @Value("${app.image.r2.secret-access-key:}") String secretAccessKey) {
        this(
                createClient(
                        required(endpoint, "R2_ENDPOINT"),
                        required(accessKeyId, "R2_ACCESS_KEY_ID"),
                        required(secretAccessKey, "R2_SECRET_ACCESS_KEY")),
                required(bucket, "R2_BUCKET"));
    }

    R2ImageStorage(S3Client client, String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @Override
    public void save(String key, String contentType, byte[] bytes) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(ImageKey.require(key))
                .contentType(contentType)
                .cacheControl(CACHE_CONTROL)
                .build();
        try {
            client.putObject(request, RequestBody.fromBytes(bytes));
        } catch (SdkException exception) {
            throw ImageStorageErrorCode.failure("save", exception);
        }
    }

    @Override
    public Optional<byte[]> load(String key) {
        if (!ImageKey.isValid(key)) return Optional.empty();
        try {
            return Optional.of(client.getObjectAsBytes(
                            GetObjectRequest.builder().bucket(bucket).key(key).build())
                    .asByteArray());
        } catch (NoSuchKeyException exception) {
            return Optional.empty();
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) return Optional.empty();
            // 목록 권한이 없는 토큰은 없는 키를 404가 아닌 403(AccessDenied)으로 받는다. 없는 사진으로 보되,
            // 토큰 권한·버킷 설정이 깨져도 같은 403이 오므로 경고로 남겨 추적한다.
            if (exception.statusCode() == 403) {
                warnDeniedAsMissing(exception);
                return Optional.empty();
            }
            throw ImageStorageErrorCode.failure("load", exception);
        } catch (SdkException exception) {
            throw ImageStorageErrorCode.failure("load", exception);
        }
    }

    @Override
    public void delete(String key) {
        if (!ImageKey.isValid(key)) return;
        try {
            client.deleteObject(
                    DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (SdkException exception) {
            throw ImageStorageErrorCode.failure("delete", exception);
        }
    }

    private static void warnDeniedAsMissing(S3Exception exception) {
        try {
            var event = LOG.atWarn()
                    .addKeyValue("event", "image_storage_denied")
                    .addKeyValue("stage", "image_storage_load")
                    .addKeyValue("reason", "R2 조회 거절(403)을 없는 사진으로 처리");
            RequestDiagnostics.exceptionFields(event, exception);
            event.log("R2 조회 거절: 없는 사진 또는 권한 문제");
        } catch (RuntimeException ignored) {
            // 로깅 실패로 응답을 바꾸지 않는다.
        }
    }

    @PreDestroy
    void close() {
        client.close();
    }

    private static S3Client createClient(String endpoint, String accessKeyId, String secretAccessKey) {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of("auto"))
                .credentialsProvider(
                        StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
                .httpClient(UrlConnectionHttpClient.create())
                .serviceConfiguration(
                        S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("R2 이미지 저장소 설정이 없습니다: " + name);
        }
        return value.strip();
    }
}
