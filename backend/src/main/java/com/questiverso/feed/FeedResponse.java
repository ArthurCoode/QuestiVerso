package com.questiverso.feed;

import java.util.List;
import java.util.Map;

import com.questiverso.contribution.ContributionResponse;
import com.questiverso.quest.DepthLevel;
import com.questiverso.quest.QuestResponse;
import com.questiverso.user.AuthorResponse;

record FeedResponse(List<Item> items, String nextCursor) {

	record Item(QuestResponse quest, Map<String, ContributionResponse> top, Reason reason) {
	}

	record Reason(String kind, AuthorResponse actor, DepthLevel level) {
	}

}
