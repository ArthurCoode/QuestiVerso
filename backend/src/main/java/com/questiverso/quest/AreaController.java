package com.questiverso.quest;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AreaController {

	private final AreaRepository areas;

	AreaController(AreaRepository areas) {
		this.areas = areas;
	}

	@GetMapping("/api/areas")
	List<AreaResponse> list() {
		return AreaResponse.from(areas.findAll());
	}

}
