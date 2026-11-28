package com.codlibs.oms.service;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.apache.commons.lang3.StringUtils.isBlank;

public class S3Service {

    public S3Client s3Client;
    private final String bucket;

    public S3Service(S3Client s3Client,
                     String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    public BufferedReader readFile(String fileKey) {
        return readFile(fileKey, null);
    }

    public BufferedReader readFile(String fileKey, String versionId) {
        var getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .versionId(isBlank(versionId) ? null : versionId)
                .build();
        return new BufferedReader(new InputStreamReader(s3Client.getObject(getObjectRequest), StandardCharsets.UTF_8));
    }

    public void uploadContent(String fileKey, String content) {
        var putObjectRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .build();
        s3Client.putObject(putObjectRequest, RequestBody.fromString(content, StandardCharsets.UTF_8));
    }
}
