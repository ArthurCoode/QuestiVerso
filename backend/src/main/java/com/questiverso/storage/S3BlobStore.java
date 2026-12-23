package com.questiverso.storage;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

class S3BlobStore implements BlobStore {

	private final S3Client client;

	private final S3Presigner presigner;

	private final String bucket;

	private final ReadLinks readLinks;

	S3BlobStore(S3Client client, S3Presigner presigner, ReadLinks readLinks, String bucket) {
		this.client = client;
		this.presigner = presigner;
		this.readLinks = readLinks;
		this.bucket = bucket;
	}

	void createBucketIfMissing() {
		try {
			client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
		}
		catch (NoSuchBucketException ex) {
			client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
		}
		catch (S3Exception ex) {
			if (ex.statusCode() != 404) {
				throw ex;
			}
			client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
		}
	}

	@Override
	public boolean available() {
		return true;
	}

	@Override
	public boolean remote() {
		return true;
	}

	@Override
	public void put(String key, byte[] bytes, String contentType) {
		client.putObject(request(key, contentType), RequestBody.fromBytes(bytes));
	}

	@Override
	public void put(String key, Path file, String contentType) {
		client.putObject(request(key, contentType), RequestBody.fromFile(file));
	}

	@Override
	public Optional<byte[]> read(String key) {
		try {
			return Optional.of(client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build()).asByteArray());
		}
		catch (NoSuchKeyException ex) {
			return Optional.empty();
		}
	}

	@Override
	public Optional<Blob> open(String key, Range range) {
		GetObjectRequest.Builder request = GetObjectRequest.builder().bucket(bucket).key(key);
		if (range != null) {
			request.range("bytes=" + range.start() + "-" + (range.end() == null ? "" : range.end()));
		}
		try {
			ResponseInputStream<GetObjectResponse> stream = client.getObject(request.build());
			GetObjectResponse response = stream.response();
			long length = response.contentLength();
			if (range == null) {
				return Optional.of(new Blob(stream, length, length, null));
			}
			String contentRange = response.contentRange();
			long total = contentRange == null ? length : Long.parseLong(contentRange.substring(contentRange.indexOf('/') + 1));
			long start = contentRange == null ? 0
					: Long.parseLong(contentRange.substring(contentRange.indexOf(' ') + 1, contentRange.indexOf('-')));
			return Optional.of(new Blob(stream, length, total, start));
		}
		catch (NoSuchKeyException ex) {
			return Optional.empty();
		}
	}

	@Override
	public void download(String key, Path target) {
		client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build(), target);
	}

	@Override
	public void delete(String key) {
		client.deleteObject(builder -> builder.bucket(bucket).key(key));
	}

	@Override
	public Upload prepareUpload(String key, String contentType, long length, Duration validity) {
		PresignedPutObjectRequest presigned = presigner.presignPutObject(builder -> builder.signatureDuration(validity)
			.putObjectRequest(put -> put.bucket(bucket).key(key).contentType(contentType).contentLength(length)));
		return new Upload(URI.create(presigned.url().toString()), Map.of("Content-Type", contentType), true);
	}

	@Override
	public Optional<ReadLink> readLink(String key) {
		return Optional.of(readLinks.sign(bucket, key));
	}

	private PutObjectRequest request(String key, String contentType) {
		return PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build();
	}

}
