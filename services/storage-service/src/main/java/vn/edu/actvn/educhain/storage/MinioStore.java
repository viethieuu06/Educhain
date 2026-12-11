package vn.edu.actvn.educhain.storage;

import io.minio.*;
import io.minio.errors.ErrorResponseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;

/** MinIO (S3) - mac dinh, dung trong docker-compose. */
@Component
@ConditionalOnProperty(name = "educhain.storage.mode", havingValue = "minio", matchIfMissing = true)
public class MinioStore implements ObjectStore {
    private final MinioClient minio;
    private final String bucket;
    private volatile boolean bucketReady;

    public MinioStore(@Value("${educhain.storage.endpoint:http://localhost:9000}") String endpoint,
                      @Value("${educhain.storage.access-key:educhain}") String accessKey,
                      @Value("${educhain.storage.secret-key:educhain-secret}") String secretKey,
                      @Value("${educhain.storage.bucket:credentials}") String bucket) {
        this.minio = MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).build();
        this.bucket = bucket;
    }

    private void ensureBucket() throws Exception {
        if (bucketReady) return;
        if (!minio.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            minio.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
        bucketReady = true;
    }

    @Override
    public void put(String id, byte[] data) throws Exception {
        ensureBucket();
        minio.putObject(PutObjectArgs.builder().bucket(bucket).object(id)
                .stream(new ByteArrayInputStream(data), data.length, -1).contentType("application/pdf").build());
    }

    @Override
    public Optional<byte[]> get(String id) throws Exception {
        ensureBucket();
        try (InputStream in = minio.getObject(GetObjectArgs.builder().bucket(bucket).object(id).build())) {
            return Optional.of(in.readAllBytes());
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) return Optional.empty();
            throw e;
        }
    }
}
