package com.questiverso.media;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.TooManyRequestsException;
import com.questiverso.guardian.MinorAccess;
import com.questiverso.moderation.BlockedFiles;
import com.questiverso.storage.BlobStore;
import com.questiverso.storage.StorageJobs;
import com.questiverso.settings.Setting;
import com.questiverso.settings.SiteSettings;

@Service
public class MediaService {

	static final long MAX_BYTES = 5L * 1024 * 1024;

	private static final int DAILY_LIMIT = 30;

	private static final Duration DAY = Duration.ofDays(1);

	private final MediaRepository media;

	private final ImageProcessor processor;

	private final Clock clock;

	private final BlobStore store;

	private final BlockedFiles blocked;

	private final MinorAccess minors;

	private final SiteSettings settings;

	MediaService(MediaRepository media, ImageProcessor processor, Clock clock, BlobStore store, BlockedFiles blocked,
			MinorAccess minors, SiteSettings settings) {
		this.settings = settings;
		this.blocked = blocked;
		this.minors = minors;
		this.store = store;
		this.media = media;
		this.processor = processor;
		this.clock = clock;
	}

	MediaResponse upload(UUID ownerId, String purposeValue, MultipartFile file) {
		MediaPurpose purpose = purposeOf(purposeValue);
		if (file == null || file.isEmpty()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "file", "Escolha uma imagem");
		}
		if (file.getSize() > MAX_BYTES) {
			throw new InvalidFieldException(HttpStatus.PAYLOAD_TOO_LARGE, "file", "Use uma imagem de até 5 MB");
		}
		if (media.countSince(ownerId, clock.instant().minus(DAY)) >= DAILY_LIMIT) {
			throw new TooManyRequestsException("Você chegou ao limite de imagens de hoje", DAY);
		}
		byte[] original = read(file);
		String sha = BlockedFiles.sha256(original);
		if (blocked.isBlocked(sha)) {
			throw new InvalidFieldException(HttpStatus.UNPROCESSABLE_CONTENT, "file", BlockedFiles.REFUSED);
		}
		ImageProcessor.Processed image = processor.process(original, purpose);
		UUID id = media.newId();
		String key = null;
		if (store.remote()) {
			key = StorageJobs.imageKey(id);
			store.put(key, image.bytes(), "image/jpeg");
		}
		media.insert(id, ownerId, purpose, image, key, sha, minors.isMinor(ownerId) || settings.on(Setting.REVIEW_MEDIA));
		return new MediaResponse(id, MediaUrls.of(id), image.width(), image.height());
	}

	Optional<Served> read(UUID id, UUID viewerId) {
		return media.findReadable(id, viewerId).flatMap(stored -> {
			if (stored.bytes() != null) {
				return Optional.of(new Served(stored.bytes(), null, stored.isPublic()));
			}
			Optional<BlobStore.ReadLink> link = store.readLink(stored.storageKey());
			if (link.isPresent()) {
				return Optional.of(new Served(null, link.get(), stored.isPublic()));
			}
			return store.read(stored.storageKey()).map(bytes -> new Served(bytes, null, stored.isPublic()));
		});
	}

	record Served(byte[] bytes, BlobStore.ReadLink link, boolean isPublic) {
	}

	public void requireUsable(UUID id, UUID ownerId, MediaPurpose purpose, String field) {
		if (id != null && !media.isUsable(id, ownerId, purpose)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Imagem não encontrada. Envie de novo");
		}
	}

	@Scheduled(fixedDelay = 6, initialDelay = 1, timeUnit = TimeUnit.HOURS)
	void deleteUnused() {
		media.deleteUnusedBefore(clock.instant().minus(DAY).truncatedTo(ChronoUnit.MICROS));
	}

	private static MediaPurpose purposeOf(String value) {
		try {
			return MediaPurpose.fromValue(value);
		}
		catch (IllegalArgumentException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "purpose", "Uso de imagem desconhecido");
		}
	}

	private static byte[] read(MultipartFile file) {
		try {
			return file.getBytes();
		}
		catch (IOException ex) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "file", "Não conseguimos receber esta imagem");
		}
	}

}
