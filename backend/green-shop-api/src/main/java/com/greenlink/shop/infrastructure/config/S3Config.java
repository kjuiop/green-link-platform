package com.greenlink.shop.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * 자체 상품 사진(#1103). 온우림 admin-api 와 같은 방식 — access key 없이 EC2 인스턴스 프로파일(IAM)로 인증.
 * 로컬은 AWS_PROFILE. 만들 때 자격증명을 확인하지 않아 설정이 없어도 서버는 뜬다.
 */
@Configuration
public class S3Config {

    @Bean
    public S3Client s3Client(@Value("${aws.s3.region}") String region) {
        return S3Client.builder()
            .region(Region.of(region))
            .credentialsProvider(DefaultCredentialsProvider.create())
            .build();
    }
}
