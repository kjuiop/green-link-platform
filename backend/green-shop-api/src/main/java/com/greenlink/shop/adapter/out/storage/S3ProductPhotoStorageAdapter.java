package com.greenlink.shop.adapter.out.storage;

import com.greenlink.shopcore.application.ownproduct.port.ProductPhotoStorage;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;

/**
 * 자체 상품 대표 사진 S3 저장(#1103). 온우림 배송 사진과 같은 버킷, 경로 shop/own-products/{brandId}/.
 * 긴 변 1200px·JPEG 85% 로 줄여 올린다. 이미지로 읽히지 않으면(ImageIO: jpg·png 등) 거절.
 * 버킷 설정(S3_BUCKET)이 비어 있으면 업로드만 SHOP_PRODUCT_006 — 서버는 정상 기동.
 */
@Component
public class S3ProductPhotoStorageAdapter implements ProductPhotoStorage {

    private static final Logger log = LoggerFactory.getLogger(S3ProductPhotoStorageAdapter.class);
    static final String PREFIX = "shop/own-products/";
    private static final int MAX_LONG_EDGE = 1200;
    private static final double JPEG_QUALITY = 0.85;

    private final S3Client s3Client;
    private final String bucket;
    private final String region;

    public S3ProductPhotoStorageAdapter(S3Client s3Client, @Value("${aws.s3.bucket:}") String bucket,
                                        @Value("${aws.s3.region}") String region) {
        this.s3Client = s3Client;
        this.bucket = bucket == null ? "" : bucket.strip();
        this.region = region;
    }

    @Override
    public String store(Long brandId, byte[] content) {
        if (bucket.isEmpty()) {
            log.warn("S3_BUCKET 설정이 없어 자체 상품 사진을 저장하지 못했습니다");
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_UNAVAILABLE);
        }
        byte[] jpeg = toJpeg(content);
        String key = PREFIX + brandId + "/" + UUID.randomUUID() + ".jpg";
        try {
            s3Client.putObject(PutObjectRequest.builder().bucket(bucket).key(key).contentType("image/jpeg").build(),
                RequestBody.fromBytes(jpeg));
        } catch (SdkException e) {
            log.warn("자체 상품 사진 S3 업로드 실패: brandId={}, {}", brandId, e.getMessage());
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_UNAVAILABLE);
        }
        return key;
    }

    @Override
    public void delete(String key) {
        if (bucket.isEmpty() || key == null || !key.startsWith(PREFIX)) {
            return;
        }
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    @Override
    public String urlOf(String key) {
        if (key == null || bucket.isEmpty()) {
            return null;
        }
        return "https://" + bucket + ".s3." + region + ".amazonaws.com/" + key;
    }

    private static byte[] toJpeg(byte[] source) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(source));
            if (image == null) {
                throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
            }
            // png 투명 배경은 JPEG 에서 검게 나오므로 흰 바탕에 그린다
            BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = rgb.createGraphics();
            try {
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, image.getWidth(), image.getHeight());
                g.drawImage(image, 0, 0, null);
            } finally {
                g.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(rgb).size(MAX_LONG_EDGE, MAX_LONG_EDGE).keepAspectRatio(true).outputFormat("jpg")
                .outputQuality(JPEG_QUALITY).toOutputStream(out);
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            if (e instanceof ShopBusinessException be) {
                throw be;
            }
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        }
    }
}
