package com.donggree.global.storage.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.donggree.global.apiPayload.exception.GeneralException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

class R2ImageStorageTest {

    private static final String NAME = "3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp";

    private final S3Client client = mock(S3Client.class);
    private final R2ImageStorage storage = new R2ImageStorage(client, "donggree-images");

    @Test
    void 저장_이름을_키로_형식과_오래_캐시를_붙여_올린다() {
        storage.save(NAME, "image/webp", new byte[] {1, 2, 3});

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("donggree-images");
        assertThat(request.getValue().key()).isEqualTo(NAME);
        assertThat(request.getValue().contentType()).isEqualTo("image/webp");
        assertThat(request.getValue().cacheControl()).isEqualTo("public, max-age=31536000, immutable");
    }

    @Test
    void 폴더가_붙은_키를_그대로_객체_키로_쓴다() {
        storage.save("club/banners/" + NAME, "image/webp", new byte[] {1});

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().key()).isEqualTo("club/banners/" + NAME);
    }

    @Test
    void 없는_사진은_빈_값이고_삭제는_키로_요청한다() {
        given(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .willReturn(
                        ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), new byte[] {7}))
                .willThrow(NoSuchKeyException.builder().build());

        assertThat(storage.load(NAME)).hasValue(new byte[] {7});
        assertThat(storage.load(NAME)).isEmpty();
        storage.delete(NAME);

        ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(client).deleteObject(request.capture());
        assertThat(request.getValue().key()).isEqualTo(NAME);
    }

    @Test
    void 목록_권한이_없어_403이_와도_없는_사진으로_보고_그_밖의_오류는_IMAGE503_1로_던진다() {
        given(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .willThrow(S3Exception.builder().statusCode(403).build())
                .willThrow(S3Exception.builder().statusCode(404).build())
                .willThrow(S3Exception.builder().statusCode(500).build());

        assertThat(storage.load(NAME)).isEmpty();
        assertThat(storage.load(NAME)).isEmpty();
        assertThatThrownBy(() -> storage.load(NAME)).isInstanceOfSatisfying(GeneralException.class, exception -> {
            assertThat(exception.getCode()).isEqualTo(ImageStorageErrorCode.UNAVAILABLE);
            assertThat(exception.getStage()).isEqualTo("image_storage_load");
            assertThat(exception.getCause()).isInstanceOf(S3Exception.class);
        });
    }

    @Test
    void 저장_삭제_실패와_연결_실패는_IMAGE503_1로_감싼다() {
        given(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .willThrow(S3Exception.builder().statusCode(403).build());
        given(client.deleteObject(any(DeleteObjectRequest.class))).willThrow(SdkClientException.create("연결 실패"));

        assertThatThrownBy(() -> storage.save(NAME, "image/webp", new byte[] {1}))
                .isInstanceOfSatisfying(GeneralException.class, exception -> {
                    assertThat(exception.getCode().getCode()).isEqualTo("IMAGE503_1");
                    assertThat(exception.getCode().getStatus().value()).isEqualTo(503);
                    assertThat(exception.getStage()).isEqualTo("image_storage_save");
                });
        assertThatThrownBy(() -> storage.delete(NAME))
                .isInstanceOfSatisfying(GeneralException.class, exception -> assertThat(exception.getStage())
                        .isEqualTo("image_storage_delete"));
    }

    @Test
    void 서버가_만든_이름_형식만_받는다() {
        S3Client untouched = mock(S3Client.class);
        R2ImageStorage guarded = new R2ImageStorage(untouched, "donggree-images");

        assertThat(guarded.load("../secret")).isEmpty();
        guarded.delete("other/key.webp");
        assertThatThrownBy(() -> guarded.save("evil.webp", "image/webp", new byte[] {1}))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(untouched);
    }

    @Test
    void 설정이_비면_시작하지_않는다() {
        assertThatThrownBy(() -> new R2ImageStorage("https://account.r2.cloudflarestorage.com", "", "id", "secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("R2_BUCKET");
        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }
}
