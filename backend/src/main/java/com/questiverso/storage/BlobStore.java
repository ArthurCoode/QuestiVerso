package com.questiverso.storage;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

public interface BlobStore {

	boolean available();

	boolean remote();

	void put(String key, byte[] bytes, String contentType);

	void put(String key, Path file, String contentType);

	Optional<byte[]> read(String key);

	Optional<Blob> open(String key, Range range);

	void download(String key, Path target);

	void delete(String key);

	Upload prepareUpload(String key, String contentType, long length, Duration validity);

	default Optional<ReadLink> readLink(String key) {
		return Optional.empty();
	}

	record Range(long start, Long end) {
	}

	record Blob(InputStream stream, long length, long total, Long start) {
	}

	record Upload(URI url, Map<String, String> headers, boolean direct) {
	}

	record ReadLink(URI url, Duration fresh) {
	}

}
