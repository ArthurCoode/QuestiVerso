package com.questiverso.lab;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

@Component
class LabGauges {

	LabGauges(MeterRegistry registry, LabRooms rooms) {
		Gauge.builder("questiverso.labs.rooms", rooms, LabRooms::openRooms)
			.description("Laboratórios com a conversa aberta na memória agora")
			.register(registry);
		Gauge.builder("questiverso.labs.connections", rooms, LabRooms::connections)
			.description("Conexões de WebSocket abertas nos laboratórios")
			.register(registry);
	}

}
