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
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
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
    /** 원본 픽셀 상한(1억). 읽을 때 건너뛰며 읽어(subsampling) 메모리는 긴 변 2400px 정도로 묶이고, 이 상한은 처리 시간용 */
    static final long MAX_PIXELS = 100_000_000L;
    /** 건너뛰며 읽은 뒤 긴 변 목표(최종 1200px 의 2배 — 축소 품질 유지) */
    private static final int DECODE_LONG_EDGE = MAX_LONG_EDGE * 2;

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

    /**
     * 해상도가 아주 큰 이미지(압축은 작아도 펼치면 수 GB)로 서버(힙 192MB)가 죽지 않게, 가로·세로만 먼저 읽어 상한을 넘으면 거절하고
     * 원본은 건너뛰며(subsampling) 읽어 메모리에 원본 크기 비트맵을 만들지 않는다.
     * 흰 바탕(png 투명 → JPEG 검정 방지)은 줄인 크기로 바로 그려 원본 크기 복사본을 만들지 않는다.
     */
    private static byte[] toJpeg(byte[] source) {
        try {
            BufferedImage image = readBounded(source);
            double scale = Math.min(1.0, (double) MAX_LONG_EDGE / Math.max(image.getWidth(), image.getHeight()));
            int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
            BufferedImage rgb = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = rgb.createGraphics();
            try {
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, w, h);
                g.drawImage(image, 0, 0, w, h, null);
            } finally {
                g.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(rgb).scale(1.0).outputFormat("jpg").outputQuality(JPEG_QUALITY).toOutputStream(out);
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            if (e instanceof ShopBusinessException be) {
                throw be;
            }
            throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
        }
    }

    private static BufferedImage readBounded(byte[] source) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            Iterator<ImageReader> readers = in == null ? java.util.Collections.emptyIterator() : ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                long pixels = (long) width * height;
                if (pixels <= 0 || pixels > MAX_PIXELS) {
                    throw new ShopBusinessException(ShopErrorCode.OWN_PRODUCT_PHOTO_INVALID);
                }
                ImageReadParam param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(width, height) / DECODE_LONG_EDGE);
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }
}
