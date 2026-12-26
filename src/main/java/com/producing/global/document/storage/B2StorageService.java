package com.producing.global.document.storage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.producing.global.config.StorageProperties;

import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
@RequiredArgsConstructor
public class B2StorageService implements StorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final StorageProperties storageProperties;

    @Override
    public void put(String key, InputStream data, long contentLength, String contentType) {

        byte[] bytes;
        try {
            bytes = data.readAllBytes();
        } catch (IOException ioe) {
            throw new UncheckedIOException("failed to read data for" + key, ioe);
        }

        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(storageProperties.bucket())
                        .key(key)
                        .contentType(contentType)
                        .contentLength(contentLength)
                        .build(),
                RequestBody.fromBytes((bytes)));

    }

    @Override
    public InputStream get(String key) {
        return s3Client.getObject(
                GetObjectRequest.builder()
                        .bucket(storageProperties.bucket())
                        .key(key)
                        .build());
    }

    @Override
    public String getAsString(String key) {
        try (InputStream in = get(key)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            in.transferTo(out);
            return out.toString(StandardCharsets.UTF_8);
        } catch (IOException ioe) {
            throw new UncheckedIOException("failed to read data for" + key, ioe);
        }
    }

    @Override
    public PresignedUrl presignGet(String key, Duration ttl) {

        var presigned = s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                        .signatureDuration(ttl)
                        .getObjectRequest(GetObjectRequest.builder()
                                .bucket(storageProperties.bucket())
                                .key(key)
                                .build())
                        .build());
        return new PresignedUrl(presigned.url().toString(),
                Instant.now().plus(ttl));
    }

    /** Removes every version. A plain delete would only hide the file and keep its content. */
    @Override
    public void delete(String key) {
        s3Client.listObjectVersionsPaginator(ListObjectVersionsRequest.builder()
                .bucket(storageProperties.bucket())
                .prefix(key)
                .build())
                .forEach(page -> {
                    page.versions().stream().filter(v -> v.key().equals(key))
                            .forEach(v -> deleteVersion(key, v.versionId()));
                    page.deleteMarkers().stream().filter(m -> m.key().equals(key))
                            .forEach(m -> deleteVersion(key, m.versionId()));
                });
    }

    private void deleteVersion(String key, String versionId) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(storageProperties.bucket())
                .key(key)
                .versionId(versionId)
                .build());
    }

    @Override
    public boolean exists(String key) {
        try {
            s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(storageProperties.bucket())
                            .key(key)
                            .build());
            return true;

        } catch (NoSuchKeyException e) {
            return false;
        }

    }

}
