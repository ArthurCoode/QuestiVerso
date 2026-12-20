package com.questiverso.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

class LocalBlobStore implements BlobStore {

	private final Path root;

	LocalBlobStore(Path root) {
		this.root = root.toAbsolutePath().normalize();
		try {
			Files.createDirectories(this.root);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public boolean available() {
		return true;
	}

	@Override
	public boolean remote() {
		return false;
	}

	@Override
	public void put(String key, byte[] bytes, String contentType) {
		try {
			Path target = pathOf(key);
			Files.createDirectories(target.getParent());
			Files.write(target, bytes);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public void put(String key, Path file, String contentType) {
		try {
			Path target = pathOf(key);
			Files.createDirectories(target.getParent());
			Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public Optional<byte[]> read(String key) {
		Path path = pathOf(key);
		if (!Files.isRegularFile(path)) {
			return Optional.empty();
		}
		try {
			return Optional.of(Files.readAllBytes(path));
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public Optional<Blob> open(String key, Range range) {
		Path path = pathOf(key);
		if (!Files.isRegularFile(path)) {
			return Optional.empty();
		}
		try {
			long total = Files.size(path);
			SeekableByteChannel channel = Files.newByteChannel(path);
			if (range == null) {
				return Optional.of(new Blob(Channels.newInputStream(channel), total, total, null));
			}
			long start = Math.min(range.start(), Math.max(0, total - 1));
			long end = range.end() == null ? total - 1 : Math.min(range.end(), total - 1);
			channel.position(start);
			InputStream stream = Channels.newInputStream(channel);
			return Optional.of(new Blob(new Limited(stream, end - start + 1), end - start + 1, total, start));
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public void download(String key, Path target) {
		try {
			Files.copy(pathOf(key), target, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public void delete(String key) {
		try {
			Files.deleteIfExists(pathOf(key));
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public Upload prepareUpload(String key, String contentType, long length, Duration validity) {
		return new Upload(URI.create(""), Map.of("Content-Type", contentType), false);
	}

	private Path pathOf(String key) {
		Path path = root.resolve(key).normalize();
		if (!path.startsWith(root)) {
			throw new IllegalArgumentException("Invalid storage key");
		}
		return path;
	}

	private static final class Limited extends InputStream {

		private final InputStream stream;

		private long left;

		Limited(InputStream stream, long left) {
			this.stream = stream;
			this.left = left;
		}

		@Override
		public int read() throws IOException {
			if (left <= 0) {
				return -1;
			}
			int value = stream.read();
			if (value >= 0) {
				left--;
			}
			return value;
		}

		@Override
		public int read(byte[] buffer, int offset, int length) throws IOException {
			if (left <= 0) {
				return -1;
			}
			int read = stream.read(buffer, offset, (int) Math.min(length, left));
			if (read > 0) {
				left -= read;
			}
			return read;
		}

		@Override
		public void close() throws IOException {
			stream.close();
		}

	}

}
