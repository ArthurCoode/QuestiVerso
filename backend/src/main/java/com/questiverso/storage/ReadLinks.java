package com.questiverso.storage;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import software.amazon.awssdk.http.SdkHttpMethod;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4FamilyHttpSigner;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4HttpSigner;
import software.amazon.awssdk.http.auth.spi.signer.HttpSigner;
import software.amazon.awssdk.identity.spi.AwsCredentialsIdentity;
import software.amazon.awssdk.utils.http.SdkHttpUtils;

final class ReadLinks {

	static final Duration WINDOW = Duration.ofMinutes(30);

	static final Duration VALIDITY = Duration.ofHours(1);

	static final String CACHE_CONTROL = "private, max-age=" + VALIDITY.toSeconds() + ", immutable";

	private final AwsV4HttpSigner signer = AwsV4HttpSigner.create();

	private final URI endpoint;

	private final String region;

	private final AwsCredentialsIdentity identity;

	private final Clock clock;

	ReadLinks(URI endpoint, String region, AwsCredentialsIdentity identity, Clock clock) {
		this.endpoint = endpoint;
		this.region = region;
		this.identity = identity;
		this.clock = clock;
	}

	BlobStore.ReadLink sign(String bucket, String key) {
		Instant now = clock.instant();
		Instant start = windowStart(now);
		Duration fresh = Duration.between(now, start.plus(WINDOW));
		return new BlobStore.ReadLink(signAt(bucket, key, start), fresh.isNegative() ? Duration.ZERO : fresh);
	}

	URI signAt(String bucket, String key, Instant signingTime) {
		String basePath = endpoint.getRawPath() == null ? "" : endpoint.getRawPath().replaceAll("/+$", "");
		SdkHttpRequest request = SdkHttpRequest.builder()
			.method(SdkHttpMethod.GET)
			.uri(endpoint)
			.encodedPath(basePath + "/" + SdkHttpUtils.urlEncode(bucket) + "/" + SdkHttpUtils.urlEncodeIgnoreSlashes(key))
			.putRawQueryParameter("response-cache-control", CACHE_CONTROL)
			.build();
		SdkHttpRequest signed = signer.sign(sign -> sign.identity(identity)
			.request(request)
			.putProperty(AwsV4HttpSigner.REGION_NAME, region)
			.putProperty(AwsV4FamilyHttpSigner.SERVICE_SIGNING_NAME, "s3")
			.putProperty(AwsV4FamilyHttpSigner.AUTH_LOCATION, AwsV4FamilyHttpSigner.AuthLocation.QUERY_STRING)
			.putProperty(AwsV4FamilyHttpSigner.EXPIRATION_DURATION, VALIDITY)
			.putProperty(AwsV4FamilyHttpSigner.PAYLOAD_SIGNING_ENABLED, false)
			.putProperty(AwsV4FamilyHttpSigner.DOUBLE_URL_ENCODE, false)
			.putProperty(AwsV4FamilyHttpSigner.NORMALIZE_PATH, false)
			.putProperty(HttpSigner.SIGNING_CLOCK, Clock.fixed(signingTime, ZoneOffset.UTC)))
			.request();
		return signed.getUri();
	}

	static Instant windowStart(Instant now) {
		long window = WINDOW.toSeconds();
		return Instant.ofEpochSecond(Math.floorDiv(now.getEpochSecond(), window) * window);
	}

}
