package com.questiverso.link;

import java.util.List;
import java.util.UUID;

record QuestMapResponse(List<Node> nodes, List<Edge> edges) {

	record Node(UUID id, String title, String type, int distance) {
	}

	record Edge(UUID from, UUID to, LinkRelation relation) {
	}

}
