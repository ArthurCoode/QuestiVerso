package com.questiverso.contribution;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.questiverso.quest.DepthLevel;
import com.questiverso.user.AuthorResponse;

public record ContributionResponse(UUID id, DepthLevel depthLevel, Angle angle, String body, List<SourceResponse> sources,
		AuthorResponse author, int thinkCount, boolean reactedByMe, Instant createdAt, Instant editedAt) {

	public static ContributionResponse from(Contribution contribution, boolean reactedByMe) {
		return new ContributionResponse(contribution.getId(), contribution.getDepthLevel(), contribution.getAngle(),
				contribution.getBody(),
				contribution.getSources()
					.stream()
					.map(source -> new SourceResponse(source.getUrl(), source.getTitle()))
					.toList(),
				AuthorResponse.from(contribution.getAuthor()), contribution.getThinkCount(), reactedByMe,
				contribution.getCreatedAt(), contribution.getEditedAt());
	}

	public record SourceResponse(String url, String title) {
	}

}
