package com.questiverso.privacy;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;
import com.questiverso.config.InvalidFieldException;
import com.questiverso.config.NotFoundException;
import com.questiverso.config.RateLimiter;
import com.questiverso.user.User;
import com.questiverso.user.UserRepository;
import com.questiverso.user.UserResponse;

import jakarta.validation.Valid;

@RestController
class PrivacyController {

	private static final ZoneId BRAZIL = ZoneId.of("America/Sao_Paulo");

	private final UserRepository users;

	private final DataExport export;

	private final RateLimiter limiter;

	private final Clock clock;

	PrivacyController(UserRepository users, DataExport export, RateLimiter limiter, Clock clock) {
		this.users = users;
		this.export = export;
		this.limiter = limiter;
		this.clock = clock;
	}

	@PutMapping("/api/me/terms")
	@Transactional
	UserResponse acceptTerms(@AuthenticationPrincipal AuthenticatedUser principal, @Valid @RequestBody AcceptTermsRequest request) {
		if (!Terms.CURRENT_VERSION.equals(request.version())) {
			throw new InvalidFieldException(HttpStatus.CONFLICT, "version", "Os termos mudaram. Recarregue a página para ler a versão nova");
		}
		User user = users.findById(principal.getId()).orElseThrow(() -> new NotFoundException("Conta não encontrada"));
		if (!user.hasAcceptedTerms(Terms.CURRENT_VERSION)) {
			user.acceptTerms(Terms.CURRENT_VERSION, clock.instant());
		}
		return UserResponse.from(user);
	}

	@GetMapping("/api/me/export")
	ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal AuthenticatedUser principal) {
		limiter.record("export:" + principal.getId(), DataExport.PER_HOUR, Duration.ofHours(1),
				"Você já baixou seus dados várias vezes. Tente de novo mais tarde");
		Map<String, Object> data = export.of(principal.getId());
		String file = "questiverso-dados-" + data.get("username") + "-" + LocalDate.now(clock.withZone(BRAZIL)) + ".json";
		return ResponseEntity.ok()
			.contentType(MediaType.APPLICATION_JSON)
			.cacheControl(CacheControl.noStore())
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file).build().toString())
			.body(data);
	}

}
