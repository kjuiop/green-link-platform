package com.greenlink.shop.adapter.out.storage;

import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class S3ProductPhotoStorageAdapterTest {

    private final S3Client s3 = mock(S3Client.class);

    private static byte[] png(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static void assertCode(Runnable r, ShopErrorCode code) {
        assertThatThrownBy(r::run).isInstanceOfSatisfying(ShopBusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void png_를_1200px_JPEG_로_줄여_브랜드_경로에_올린다() throws Exception {
        var adapter = new S3ProductPhotoStorageAdapter(s3, "bucket-a", "ap-northeast-2");

        String key = adapter.store(2L, png(2400, 1200));

        assertThat(key).startsWith("shop/own-products/2/").endsWith(".jpg");
        ArgumentCaptor<PutObjectRequest> req = ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3).putObject(req.capture(), body.capture());
        assertThat(req.getValue().bucket()).isEqualTo("bucket-a");
        assertThat(req.getValue().key()).isEqualTo(key);
        assertThat(req.getValue().contentType()).isEqualTo("image/jpeg");
        BufferedImage stored = ImageIO.read(body.getValue().contentStreamProvider().newStream());
        assertThat(stored.getWidth()).isEqualTo(1200);
        assertThat(stored.getHeight()).isEqualTo(600);
        assertThat(adapter.urlOf(key)).isEqualTo("https://bucket-a.s3.ap-northeast-2.amazonaws.com/" + key);
    }

    @Test
    void 이미지가_아니면_올리지_않는다() {
        var adapter = new S3ProductPhotoStorageAdapter(s3, "bucket-a", "ap-northeast-2");
        assertCode(() -> adapter.store(2L, "not image".getBytes()), ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        verifyNoInteractions(s3);
    }

    @Test
    void 버킷_설정이_없으면_준비_안_됨이고_주소도_없다() throws Exception {
        var adapter = new S3ProductPhotoStorageAdapter(s3, " ", "ap-northeast-2");
        byte[] image = png(10, 10);
        assertCode(() -> adapter.store(2L, image), ShopErrorCode.OWN_PRODUCT_PHOTO_UNAVAILABLE);
        assertThat(adapter.urlOf("shop/own-products/2/a.jpg")).isNull();
        adapter.delete("shop/own-products/2/a.jpg");
        verifyNoInteractions(s3);
    }

    @Test
    void S3_오류는_준비_안_됨으로_바꾼다() throws Exception {
        var adapter = new S3ProductPhotoStorageAdapter(s3, "bucket-a", "ap-northeast-2");
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
            .thenThrow(S3Exception.builder().message("denied").build());
        byte[] image = png(10, 10);
        assertCode(() -> adapter.store(2L, image), ShopErrorCode.OWN_PRODUCT_PHOTO_UNAVAILABLE);
    }

    @Test
    void 자체_상품_경로가_아닌_key_는_지우지_않는다() {
        var adapter = new S3ProductPhotoStorageAdapter(s3, "bucket-a", "ap-northeast-2");
        adapter.delete("orders/1/a.jpg");
        verifyNoInteractions(s3);
        adapter.delete("shop/own-products/2/a.jpg");
        ArgumentCaptor<DeleteObjectRequest> req = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(req.capture());
        assertThat(req.getValue().key()).isEqualTo("shop/own-products/2/a.jpg");
    }

    @Test
    void 해상도가_상한을_넘으면_펼치기_전에_거절한다() throws Exception {
        var adapter = new S3ProductPhotoStorageAdapter(s3, "bucket-a", "ap-northeast-2");
        // 10001 x 10000 = 1억 초과. 1비트 흑백이라 파일·생성 메모리는 작다
        BufferedImage huge = new BufferedImage(10001, 10000, BufferedImage.TYPE_BYTE_BINARY);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(huge, "png", out);
        byte[] bytes = out.toByteArray();
        assertCode(() -> adapter.store(2L, bytes), ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        verifyNoInteractions(s3);
    }

    @Test
    void 큰_사진은_건너뛰며_읽어도_긴_변_1200px_로_올린다() throws Exception {
        var adapter = new S3ProductPhotoStorageAdapter(s3, "bucket-a", "ap-northeast-2");
        adapter.store(2L, png(6000, 4000));
        ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3).putObject(any(PutObjectRequest.class), body.capture());
        BufferedImage stored = ImageIO.read(body.getValue().contentStreamProvider().newStream());
        assertThat(stored.getWidth()).isEqualTo(1200);
        assertThat(stored.getHeight()).isEqualTo(800);
    }
}
