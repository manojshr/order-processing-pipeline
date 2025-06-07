package com.codlibs.oms.service;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class S3Service {

    public S3Client s3Client;
    private final String bucket;

    public S3Service(S3Client s3Client,
                     String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    public BufferedReader bufferFile(String fileKey) {
        return new BufferedReader(new InputStreamReader(openFileForReading(fileKey), StandardCharsets.UTF_8));
    }

    public ResponseInputStream<GetObjectResponse> openFileForReading(String fileKey) {
        var getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .build();
        return s3Client.getObject(getObjectRequest);
    }

    public void uploadContent(String fileKey, String content) {
        var putObjectRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .build();
        s3Client.putObject(putObjectRequest, RequestBody.fromString(content, StandardCharsets.UTF_8));
    }
}
