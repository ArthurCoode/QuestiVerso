package com.questiverso.storage;

import java.net.URI;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration(proxyBeanMethods = false)
class StorageConfig {

	@Bean
	BlobStore blobStore(@Value("${questiverso.storage.s3.endpoint:}") String endpoint,
			@Value("${questiverso.storage.s3.bucket:}") String bucket,
			@Value("${questiverso.storage.s3.access-key:}") String accessKey,
			@Value("${questiverso.storage.s3.secret-key:}") String secretKey,
			@Value("${questiverso.storage.s3.region:auto}") String region,
			@Value("${questiverso.storage.s3.create-bucket:false}") boolean createBucket,
			@Value("${questiverso.storage.local-dir:}") String localDir) {
		if (!bucket.isBlank()) {
			StaticCredentialsProvider credentials = StaticCredentialsProvider
				.create(AwsBasicCredentials.create(accessKey, secretKey));
			S3Configuration paths = S3Configuration.builder().pathStyleAccessEnabled(true).build();
			S3Client client = S3Client.builder()
				.httpClientBuilder(UrlConnectionHttpClient.builder())
				.endpointOverride(URI.create(endpoint))
				.region(Region.of(region))
				.credentialsProvider(credentials)
				.serviceConfiguration(paths)
				.build();
			S3Presigner presigner = S3Presigner.builder()
				.endpointOverride(URI.create(endpoint))
				.region(Region.of(region))
				.credentialsProvider(credentials)
				.serviceConfiguration(paths)
				.build();
			S3BlobStore store = new S3BlobStore(client, presigner, bucket);
			if (createBucket) {
				store.createBucketIfMissing();
			}
			return store;
		}
		if (!localDir.isBlank()) {
			return new LocalBlobStore(Path.of(localDir));
		}
		return new NoBlobStore();
	}

}
