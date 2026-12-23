package com.producing.global.config;

import java.net.URI;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@RequiredArgsConstructor
public class S3Config {

    private final StorageProperties storageProperties;

    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
        .endpointOverride(URI.create(storageProperties.endpoint()))
        .region(Region.of(storageProperties.region()))
        .credentialsProvider(
            StaticCredentialsProvider.create(
                AwsBasicCredentials.create(
                    storageProperties.keyId(),
                    storageProperties.applicationKey()
                )
            ))
        .serviceConfiguration(
            S3Configuration.builder()
            .pathStyleAccessEnabled(storageProperties.pathStyleaccess())
            .chunkedEncodingEnabled(false) // for uploading pdfs
            .build()
        )    
        .build();
    }

    //for downloading pdf or object
    @Bean
    public S3Presigner s3Presigner() {
        return S3Presigner.builder()
        .endpointOverride(URI.create(storageProperties.endpoint()))
        .region(Region.of(storageProperties.region()))
        .credentialsProvider(
            StaticCredentialsProvider.create(
                AwsBasicCredentials.create(
                    storageProperties.keyId(),
                    storageProperties.applicationKey()
                )
            ))
        .serviceConfiguration(
            S3Configuration.builder()
            .pathStyleAccessEnabled(storageProperties.pathStyleaccess())
            .build()
        )    
        .build();
    }

}
