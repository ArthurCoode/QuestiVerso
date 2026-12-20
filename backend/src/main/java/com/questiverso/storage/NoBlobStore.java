package com.questiverso.storage;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;

class NoBlobStore implements BlobStore {

	@Override
	public boolean available() {
		return false;
	}

	@Override
	public boolean remote() {
		return false;
	}

	@Override
	public void put(String key, byte[] bytes, String contentType) {
		throw unavailable();
	}

	@Override
	public void put(String key, Path file, String contentType) {
		throw unavailable();
	}

	@Override
	public Optional<byte[]> read(String key) {
		return Optional.empty();
	}

	@Override
	public Optional<Blob> open(String key, Range range) {
		return Optional.empty();
	}

	@Override
	public void download(String key, Path target) {
		throw unavailable();
	}

	@Override
	public void delete(String key) {
	}

	@Override
	public Upload prepareUpload(String key, String contentType, long length, Duration validity) {
		throw unavailable();
	}

	private static IllegalStateException unavailable() {
		return new IllegalStateException("No file storage configured");
	}

}
