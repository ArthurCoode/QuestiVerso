package com.questiverso.feed;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.questiverso.auth.AuthenticatedUser;

@RestController
class FeedController {

	private final FeedService feed;

	FeedController(FeedService feed) {
		this.feed = feed;
	}

	@GetMapping("/api/feed")
	FeedResponse read(@AuthenticationPrincipal AuthenticatedUser reader,
			@RequestParam(defaultValue = "for_you") FeedTab tab, @RequestParam(required = false) String cursor) {
		return feed.read(tab, cursor, reader == null ? null : reader.getId());
	}

}
