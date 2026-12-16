package com.questiverso.media;

import java.time.Duration;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.config.NotFoundException;

@RestController
@RequestMapping("/api/media")
class MediaController {

	private final MediaService media;

	MediaController(MediaService media) {
		this.media = media;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	MediaResponse upload(@AuthenticationPrincipal AuthenticatedUser owner, @RequestParam String purpose,
			@RequestPart(name = "file", required = false) MultipartFile file) {
		return media.upload(owner.getId(), purpose, file);
	}

	@GetMapping("/{id}")
	ResponseEntity<byte[]> read(@AuthenticationPrincipal AuthenticatedUser viewer, @PathVariable UUID id) {
		MediaRepository.Stored stored = media.read(id, viewer == null ? null : viewer.getId())
			.orElseThrow(() -> new NotFoundException("Imagem não encontrada"));
		CacheControl cache = stored.isPublic() ? CacheControl.maxAge(Duration.ofHours(1)).cachePublic()
				: CacheControl.noStore();
		return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(cache).body(stored.bytes());
	}

}
