package com.questiverso.storage;

import java.nio.file.Path;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.micrometer.core.instrument.MeterRegistry;

@Configuration(proxyBeanMethods = false)
class StorageConfig {

	@Bean
	S3Clients s3Clients(@Value("${questiverso.storage.s3.endpoint:}") String endpoint,
			@Value("${questiverso.storage.s3.access-key:}") String accessKey,
			@Value("${questiverso.storage.s3.secret-key:}") String secretKey,
			@Value("${questiverso.storage.s3.region:auto}") String region) {
		return new S3Clients(endpoint, region, accessKey, secretKey);
	}

	@Bean
	BlobStore blobStore(S3Clients clients, @Value("${questiverso.storage.s3.bucket:}") String bucket,
			@Value("${questiverso.storage.s3.create-bucket:false}") boolean createBucket,
			@Value("${questiverso.storage.local-dir:}") String localDir, Clock clock) {
		if (!bucket.isBlank()) {
			S3BlobStore store = new S3BlobStore(clients.client(), clients.presigner(), clients.readLinks(clock), bucket);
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

	@Bean
	BackupWatch backupWatch(S3Clients clients, @Value("${questiverso.backup.bucket:}") String bucket,
			@Value("${questiverso.backup.prefix:postgres/}") String prefix, MeterRegistry registry) {
		return new BackupWatch(bucket.isBlank() ? null : clients.client(), bucket, prefix, registry);
	}

}
