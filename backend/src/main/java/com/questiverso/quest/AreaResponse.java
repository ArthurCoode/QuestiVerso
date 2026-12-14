package com.questiverso.quest;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

record AreaResponse(String slug, String name) {

	static List<AreaResponse> from(Collection<Area> areas) {
		return areas.stream()
			.sorted(Comparator.comparing(Area::getSlug))
			.map(area -> new AreaResponse(area.getSlug(), area.getName()))
			.toList();
	}

}
