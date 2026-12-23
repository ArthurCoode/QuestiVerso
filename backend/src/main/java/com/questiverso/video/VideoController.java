package com.questiverso.video;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.config.NotFoundException;
import com.questiverso.storage.BlobStore;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
class VideoController {

	private static final Pattern RANGE = Pattern.compile("bytes=(\\d+)-(\\d*)");

	private static final MediaType VTT = MediaType.parseMediaType("text/vtt;charset=UTF-8");

	private final VideoService videos;

	VideoController(VideoService videos) {
		this.videos = videos;
	}

	@GetMapping("/api/videos/config")
	VideoConfigResponse config() {
		return videos.config();
	}

	@PostMapping("/api/videos")
	@ResponseStatus(HttpStatus.CREATED)
	VideoUpload create(@AuthenticationPrincipal AuthenticatedUser owner, @Valid @RequestBody CreateVideoRequest request) {
		return videos.create(owner.getId(), request);
	}

	@PutMapping("/api/videos/{id}/file")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void receive(@AuthenticationPrincipal AuthenticatedUser owner, @PathVariable UUID id, HttpServletRequest request)
			throws IOException {
		videos.receive(owner.getId(), id, request.getInputStream());
	}

	@PostMapping("/api/videos/{id}/complete")
	VideoResponse complete(@AuthenticationPrincipal AuthenticatedUser owner, @PathVariable UUID id) {
		return videos.complete(owner.getId(), id);
	}

	@GetMapping("/api/videos/{id}")
	VideoResponse status(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		return videos.status(idOf(viewer), id);
	}

	@PutMapping("/api/videos/{id}/captions")
	VideoResponse captions(@AuthenticationPrincipal AuthenticatedUser owner, @PathVariable UUID id,
			@Valid @RequestBody CaptionsRequest request) {
		return videos.setCaptions(owner.getId(), id, request.text());
	}

	@DeleteMapping("/api/videos/{id}/captions")
	VideoResponse removeCaptions(@AuthenticationPrincipal AuthenticatedUser owner, @PathVariable UUID id) {
		return videos.setCaptions(owner.getId(), id, null);
	}

	@GetMapping("/api/videos/{id}/captions")
	ResponseEntity<String> readCaptions(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		String captions = videos.captions(idOf(viewer), id).orElseThrow(() -> new NotFoundException("Legenda não encontrada"));
		return ResponseEntity.ok().contentType(VTT).cacheControl(CacheControl.noCache()).body(captions);
	}

	@GetMapping("/api/videos/{id}/stream")
	ResponseEntity<StreamingResponseBody> stream(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id,
			@RequestHeader(name = HttpHeaders.RANGE, required = false) String range) {
		VideoService.Served served = videos.stream(idOf(viewer), id, rangeOf(range));
		if (served.link() != null) {
			return redirect(served.link());
		}
		BlobStore.Blob blob = served.blob();
		ResponseEntity.BodyBuilder response = blob.start() == null ? ResponseEntity.ok()
				: ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
					.header(HttpHeaders.CONTENT_RANGE,
							"bytes " + blob.start() + "-" + (blob.start() + blob.length() - 1) + "/" + blob.total());
		return response.contentType(MediaType.parseMediaType("video/mp4"))
			.contentLength(blob.length())
			.header(HttpHeaders.ACCEPT_RANGES, "bytes")
			.cacheControl(cache(served))
			.body(output -> {
				try (InputStream input = blob.stream()) {
					input.transferTo(output);
				}
			});
	}

	@GetMapping("/api/videos/{id}/poster")
	ResponseEntity<StreamingResponseBody> poster(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		VideoService.Served served = videos.poster(idOf(viewer), id);
		if (served.link() != null) {
			return redirect(served.link());
		}
		return ResponseEntity.ok()
			.contentType(MediaType.IMAGE_JPEG)
			.contentLength(served.blob().length())
			.cacheControl(cache(served))
			.body(output -> {
				try (InputStream input = served.blob().stream()) {
					input.transferTo(output);
				}
			});
	}

	private static ResponseEntity<StreamingResponseBody> redirect(BlobStore.ReadLink link) {
		return ResponseEntity.status(HttpStatus.FOUND)
			.location(link.url())
			.cacheControl(CacheControl.maxAge(link.fresh()).cachePrivate())
			.build();
	}

	private static CacheControl cache(VideoService.Served served) {
		return served.isPublic() ? CacheControl.maxAge(Duration.ofDays(1)).cachePublic() : CacheControl.noStore();
	}

	private static BlobStore.Range rangeOf(String header) {
		if (header == null) {
			return null;
		}
		Matcher matcher = RANGE.matcher(header.strip());
		if (!matcher.matches()) {
			return null;
		}
		long start = Long.parseLong(matcher.group(1));
		Long end = matcher.group(2).isEmpty() ? null : Long.parseLong(matcher.group(2));
		return end != null && end < start ? null : new BlobStore.Range(start, end);
	}

	private static UUID idOf(AuthenticatedUser user) {
		return user == null ? null : user.getId();
	}

}
