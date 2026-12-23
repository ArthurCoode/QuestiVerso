package com.questiverso.lab;

import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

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
			@Value("${questiverso.lab.allowed-origins:http://localhost:[*],http://127.0.0.1:[*]}") String[] allowedOrigins,
			@Value("${questiverso.site-url:}") String siteUrl) {
		this.handler = handler;
		this.allowedOrigins = origins(allowedOrigins, siteUrl);
	}

	static String[] origins(String[] configured, String siteUrl) {
		Set<String> origins = new LinkedHashSet<>();
		String site = originOf(siteUrl);
		if (site != null) {
			origins.add(site);
		}
		Arrays.stream(configured).map(String::trim).filter(origin -> !origin.isEmpty()).forEach(origins::add);
		return origins.toArray(String[]::new);
	}

	private static String originOf(String url) {
		if (url == null || url.isBlank()) {
			return null;
		}
		try {
			URI uri = URI.create(url.trim());
			if (uri.getScheme() == null || uri.getHost() == null) {
				return null;
			}
			return uri.getScheme() + "://" + uri.getHost() + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(handler, "/api/labs/*/socket")
			.addInterceptors(new LabHandshakeInterceptor())
			.setAllowedOriginPatterns(allowedOrigins);
	}

}
