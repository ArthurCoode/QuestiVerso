package com.questiverso.lab;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration(proxyBeanMethods = false)
@EnableWebSocket
@EnableScheduling
class LabSocketConfig implements WebSocketConfigurer {

	private final LabSocketHandler handler;

	private final String[] allowedOrigins;

	LabSocketConfig(LabSocketHandler handler,
			@Value("${questiverso.lab.allowed-origins:http://localhost:[*],http://127.0.0.1:[*]}") String[] allowedOrigins) {
		this.handler = handler;
		this.allowedOrigins = allowedOrigins;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(handler, "/api/labs/*/socket")
			.addInterceptors(new LabHandshakeInterceptor())
			.setAllowedOriginPatterns(allowedOrigins);
	}

}
