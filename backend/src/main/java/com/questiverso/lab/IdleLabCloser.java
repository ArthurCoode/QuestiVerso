package com.questiverso.lab;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class IdleLabCloser {

	private final LabService labs;

	IdleLabCloser(LabService labs) {
		this.labs = labs;
	}

	@Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
	void endIdleLabs() {
		labs.endIdleLabs();
	}

	@Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
	void followSchedule() {
		labs.followSchedule();
	}

}
