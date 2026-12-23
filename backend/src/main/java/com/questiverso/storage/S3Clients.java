package com.questiverso.storage;

import java.net.URI;
import java.time.Clock;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

record S3Clients(String endpoint, String region, String accessKey, String secretKey) {

	private StaticCredentialsProvider credentials() {
		return StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
	}

	private static S3Configuration paths() {
		return S3Configuration.builder().pathStyleAccessEnabled(true).build();
	}

	S3Client client() {
		return S3Client.builder()
			.httpClientBuilder(UrlConnectionHttpClient.builder())
			.endpointOverride(URI.create(endpoint))
			.region(Region.of(region))
			.credentialsProvider(credentials())
			.serviceConfiguration(paths())
			.build();
	}

	ReadLinks readLinks(Clock clock) {
		return new ReadLinks(URI.create(endpoint), region, AwsBasicCredentials.create(accessKey, secretKey), clock);
	}

	S3Presigner presigner() {
		return S3Presigner.builder()
			.endpointOverride(URI.create(endpoint))
			.region(Region.of(region))
			.credentialsProvider(credentials())
			.serviceConfiguration(paths())
			.build();
	}

}
