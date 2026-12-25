package com.questiverso.video;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.questiverso.config.ForbiddenException;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.config.TooManyRequestsException;
import com.questiverso.guardian.MinorAccess;
import com.questiverso.moderation.BlockedFiles;
import com.questiverso.storage.BlobStore;
import com.questiverso.settings.Setting;
import com.questiverso.settings.SiteSettings;

import jakarta.persistence.EntityManager;

@Service
public class VideoService implements DisposableBean {

	static final long MAX_BYTES = 100L * 1024 * 1024;

	static final int MAX_SECONDS = 180;

	static final int DAILY_LIMIT = 5;

	static final List<String> TYPES = List.of("video/mp4", "video/webm", "video/quicktime");

	private static final Duration UPLOAD_VALIDITY = Duration.ofMinutes(30);

	private static final Duration DAY = Duration.ofDays(1);

	private static final Logger log = LoggerFactory.getLogger(VideoService.class);

	private final VideoRepository videos;

	private final VideoProcessor processor;

	private final BlobStore store;

	private final EntityManager entities;

	private final Clock clock;

	private final ExecutorService work = Executors.newVirtualThreadPerTaskExecutor();

	private final Semaphore slots;

	private final BlockedFiles blocked;

	private final MinorAccess minors;

	private final SiteSettings settings;

	VideoService(VideoRepository videos, VideoProcessor processor, BlobStore store, EntityManager entities, Clock clock,
			BlockedFiles blocked, MinorAccess minors, SiteSettings settings, @Value("${questiverso.video.workers:1}") int workers) {
		this.settings = settings;
		this.slots = new Semaphore(Math.max(1, workers));
		this.blocked = blocked;
		this.minors = minors;
		this.videos = videos;
		this.processor = processor;
		this.store = store;
		this.entities = entities;
		this.clock = clock;
	}

	boolean enabled() {
		return store.available() && processor.installed();
	}

	VideoConfigResponse config() {
		return new VideoConfigResponse(enabled() && settings.on(Setting.VIDEOS), MAX_BYTES, MAX_SECONDS, TYPES);
	}

	VideoUpload create(UUID ownerId, CreateVideoRequest request) {
		requireEnabled();
		String type = request.contentType().toLowerCase().split(";")[0].strip();
		if (!TYPES.contains(type)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "file", "Use um vídeo MP4, WebM ou MOV");
		}
		if (request.size() > MAX_BYTES) {
			throw new InvalidFieldException(HttpStatus.PAYLOAD_TOO_LARGE, "file", "Use um vídeo de até 100 MB");
		}
		if (videos.countSince(ownerId, clock.instant().minus(DAY)) >= DAILY_LIMIT) {
			throw new TooManyRequestsException("Você chegou ao limite de vídeos de hoje", DAY);
		}
		UUID id = videos.create(ownerId, type, request.size(), minors.isMinor(ownerId) || settings.on(Setting.REVIEW_MEDIA));
		BlobStore.Upload upload = store.prepareUpload(VideoRepository.originalKey(id), type, request.size(), UPLOAD_VALIDITY);
		String url = upload.direct() ? upload.url().toString() : "/api/videos/" + id + "/file";
		return new VideoUpload(id, url, upload.headers(), upload.direct(), MAX_BYTES, MAX_SECONDS);
	}

	void receive(UUID ownerId, UUID id, InputStream body) {
		VideoRepository.Row video = own(ownerId, id);
		if (!"uploading".equals(video.status()) || store.remote()) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "file", "Este vídeo já foi enviado");
		}
		Path temp = null;
		try {
			temp = Files.createTempFile("qv-upload", ".bin");
			try (InputStream limited = body) {
				long copied = copyAtMost(limited, temp, video.declaredBytes());
				if (copied != video.declaredBytes()) {
					throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "file", "O vídeo chegou incompleto. Envie de novo");
				}
			}
			store.put(video.originalKey(), temp, video.contentType());
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		finally {
			deleteQuietly(temp);
		}
	}

	VideoResponse complete(UUID ownerId, UUID id) {
		VideoRepository.Row video = own(ownerId, id);
		if (!"uploading".equals(video.status())) {
			return video.response();
		}
		Optional<BlobStore.Blob> stored = store.open(video.originalKey(), new BlobStore.Range(0, 0L));
		if (stored.isEmpty()) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "file", "O vídeo ainda não chegou. Envie de novo");
		}
		try (InputStream ignored = stored.get().stream()) {
			if (stored.get().total() > MAX_BYTES) {
				videos.fail(id, "Use um vídeo de até 100 MB");
				return videos.find(id).orElseThrow().response();
			}
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		if (videos.startProcessing(id)) {
			afterCommit(() -> work.execute(() -> process(id)));
		}
		return videos.find(id).orElseThrow().response();
	}

	VideoResponse status(UUID viewerId, UUID id) {
		return videos.findReadable(id, viewerId).map(VideoRepository.Row::response).orElseThrow(VideoService::notFound);
	}

	VideoResponse setCaptions(UUID ownerId, UUID id, String text) {
		own(ownerId, id);
		String vtt = text == null ? null : Captions.toWebVtt(text);
		if (text != null && vtt == null) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, "text", "Use uma legenda em WebVTT (.vtt) ou SubRip (.srt)");
		}
		videos.setCaptions(id, vtt);
		return videos.find(id).orElseThrow().response();
	}

	Optional<String> captions(UUID viewerId, UUID id) {
		return videos.captions(id, viewerId);
	}

	Served stream(UUID viewerId, UUID id, BlobStore.Range range) {
		VideoRepository.Row video = readyFor(viewerId, id);
		Optional<BlobStore.ReadLink> link = store.readLink(video.videoKey());
		if (link.isPresent()) {
			return new Served(null, link.get(), false);
		}
		BlobStore.Blob blob = store.open(video.videoKey(), range).orElseThrow(VideoService::notFound);
		return new Served(blob, null, videos.isPublic(id));
	}

	Served poster(UUID viewerId, UUID id) {
		VideoRepository.Row video = readyFor(viewerId, id);
		Optional<BlobStore.ReadLink> link = store.readLink(video.posterKey());
		if (link.isPresent()) {
			return new Served(null, link.get(), false);
		}
		BlobStore.Blob blob = store.open(video.posterKey(), null).orElseThrow(VideoService::notFound);
		return new Served(blob, null, videos.isPublic(id));
	}

	public Video requireUsable(UUID id, UUID ownerId, String field) {
		if (id == null) {
			return null;
		}
		if (!videos.isUsable(id, ownerId)) {
			throw new InvalidFieldException(HttpStatus.BAD_REQUEST, field, "Vídeo não encontrado ou ainda em conversão");
		}
		return entities.find(Video.class, id);
	}

	@EventListener(ApplicationReadyEvent.class)
	void resumeProcessing() {
		if (enabled()) {
			videos.processing().forEach(id -> work.execute(() -> process(id)));
		}
	}

	@Scheduled(fixedDelay = 6, initialDelay = 1, timeUnit = TimeUnit.HOURS)
	void deleteUnused() {
		videos.deleteUnusedBefore(clock.instant().minus(DAY));
	}

	void process(UUID id) {
		Path folder = null;
		try {
			slots.acquire();
			VideoRepository.Row video = videos.find(id).orElse(null);
			if (video == null || !"processing".equals(video.status())) {
				return;
			}
			folder = Files.createTempDirectory("qv-video");
			Path source = folder.resolve("original");
			Path converted = folder.resolve("video.mp4");
			Path poster = folder.resolve("poster.jpg");
			store.download(video.originalKey(), source);
			String sha;
			try (var input = Files.newInputStream(source)) {
				sha = BlockedFiles.sha256(input);
			}
			videos.fingerprint(id, sha);
			if (blocked.isBlocked(sha)) {
				store.delete(video.originalKey());
				throw new VideoProcessor.VideoException(BlockedFiles.REFUSED);
			}
			VideoProcessor.Probe original = processor.probe(source);
			if (original.durationMs() > (MAX_SECONDS + 1) * 1000) {
				throw new VideoProcessor.VideoException("Use um vídeo de até 3 minutos");
			}
			processor.convert(source, converted, poster, MAX_SECONDS, original.durationMs());
			VideoProcessor.Probe result = processor.probe(converted);
			store.put(VideoRepository.videoKey(id), converted, "video/mp4");
			store.put(VideoRepository.posterKey(id), poster, "image/jpeg");
			videos.ready(id, VideoRepository.videoKey(id), VideoRepository.posterKey(id), Files.size(converted), result);
			store.delete(video.originalKey());
		}
		catch (VideoProcessor.VideoException ex) {
			if (ex.details() != null) {
				log.warn("Video {} failed: {}", id, ex.details().length() > 2000 ? ex.details().substring(ex.details().length() - 2000) : ex.details());
			}
			videos.fail(id, ex.getMessage());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		catch (IOException | RuntimeException ex) {
			log.warn("Video {} failed", id, ex);
			videos.fail(id, "Não conseguimos converter este vídeo agora");
		}
		finally {
			slots.release();
			deleteFolder(folder);
		}
	}

	@Override
	public void destroy() {
		work.shutdownNow();
	}

	private VideoRepository.Row readyFor(UUID viewerId, UUID id) {
		VideoRepository.Row video = videos.findReadable(id, viewerId).orElseThrow(VideoService::notFound);
		if (!"ready".equals(video.status())) {
			throw notFound();
		}
		return video;
	}

	private VideoRepository.Row own(UUID ownerId, UUID id) {
		VideoRepository.Row video = videos.find(id).orElseThrow(VideoService::notFound);
		if (!video.ownerId().equals(ownerId)) {
			throw new ForbiddenException("Este vídeo é de outra pessoa");
		}
		return video;
	}

	private void requireEnabled() {
		if (!enabled()) {
			throw new InvalidFieldException(HttpStatus.SERVICE_UNAVAILABLE, "file", "Envio de vídeo ainda não está disponível");
		}
		if (!settings.on(Setting.VIDEOS)) {
			throw new InvalidFieldException(HttpStatus.SERVICE_UNAVAILABLE, "file", SiteSettings.VIDEOS_OFF);
		}
	}

	private static long copyAtMost(InputStream input, Path target, long max) throws IOException {
		byte[] buffer = new byte[64 * 1024];
		long total = 0;
		try (var output = Files.newOutputStream(target)) {
			int read;
			while ((read = input.read(buffer)) != -1) {
				total += read;
				if (total > max) {
					throw new InvalidFieldException(HttpStatus.PAYLOAD_TOO_LARGE, "file", "O vídeo é maior do que o informado");
				}
				output.write(buffer, 0, read);
			}
		}
		return total;
	}

	private static void afterCommit(Runnable action) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

				@Override
				public void afterCommit() {
					action.run();
				}

			});
		}
		else {
			action.run();
		}
	}

	private static void deleteQuietly(Path path) {
		if (path != null) {
			try {
				Files.deleteIfExists(path);
			}
			catch (IOException ignored) {
			}
		}
	}

	private static void deleteFolder(Path folder) {
		if (folder == null) {
			return;
		}
		try (var files = Files.list(folder)) {
			files.forEach(VideoService::deleteQuietly);
		}
		catch (IOException ignored) {
		}
		deleteQuietly(folder);
	}

	private static NotFoundException notFound() {
		return new NotFoundException("Vídeo não encontrado");
	}

	record Served(BlobStore.Blob blob, BlobStore.ReadLink link, boolean isPublic) {
	}

}
