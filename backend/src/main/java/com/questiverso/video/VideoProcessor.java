package com.questiverso.video;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class VideoProcessor {

	static final int MAX_SIDE = 1280;

	private static final long TIMEOUT_MINUTES = 10;

	private final String ffmpeg;

	private final String ffprobe;

	private final JsonMapper json;

	private final boolean installed;

	private final List<String> lowPriority;

	private final String threads;

	VideoProcessor(@Value("${questiverso.video.ffmpeg:ffmpeg}") String ffmpeg,
			@Value("${questiverso.video.ffprobe:ffprobe}") String ffprobe,
			@Value("${questiverso.video.threads:2}") int threads, JsonMapper json) {
		this.threads = Integer.toString(Math.max(1, threads));
		this.lowPriority = Files.isExecutable(Path.of("/usr/bin/nice")) ? List.of("/usr/bin/nice", "-n", "10") : List.of();
		this.ffmpeg = ffmpeg;
		this.ffprobe = ffprobe;
		this.json = json;
		this.installed = works(ffmpeg) && works(ffprobe);
	}

	boolean installed() {
		return installed;
	}

	Probe probe(Path file) {
		String output = run(List.of(ffprobe, "-v", "error", "-show_entries", "stream=codec_type,width,height:format=duration",
				"-of", "json", file.toString()));
		JsonNode root = json.readTree(output);
		double seconds = root.path("format").path("duration").asDouble(0);
		int width = 0;
		int height = 0;
		for (JsonNode stream : root.path("streams")) {
			if ("video".equals(stream.path("codec_type").asString(""))) {
				width = stream.path("width").asInt(0);
				height = stream.path("height").asInt(0);
				break;
			}
		}
		if (width == 0 || height == 0) {
			throw new VideoException("Não encontramos imagem neste arquivo. Envie um vídeo");
		}
		return new Probe((int) Math.round(seconds * 1000), width, height);
	}

	void convert(Path source, Path video, Path poster, int maxSeconds, int durationMs) {
		String scale = "scale='if(gt(iw,ih),min(%1$d,iw),-2)':'if(gt(iw,ih),-2,min(%1$d,ih))'".formatted(MAX_SIDE);
		run(List.of(ffmpeg, "-y", "-i", source.toString(), "-t", Integer.toString(maxSeconds), "-map", "0:v:0", "-map", "0:a:0?",
				"-map_metadata", "-1", "-vf", scale, "-threads", threads, "-c:v", "libx264", "-preset", "veryfast", "-crf", "28", "-pix_fmt", "yuv420p",
				"-c:a", "aac", "-b:a", "96k", "-ac", "2", "-movflags", "+faststart", video.toString()));
		String at = durationMs > 2000 ? "1" : "0";
		run(List.of(ffmpeg, "-y", "-ss", at, "-i", video.toString(), "-frames:v", "1", "-q:v", "4", poster.toString()));
	}

	private String run(List<String> command) {
		Path log = null;
		try {
			log = Files.createTempFile("qv-ffmpeg", ".log");
			List<String> full = new ArrayList<>(lowPriority);
			full.addAll(command);
			Process process = new ProcessBuilder(full).redirectErrorStream(true)
				.redirectOutput(log.toFile())
				.start();
			if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
				process.destroyForcibly();
				throw new VideoException("A conversão demorou demais. Tente um vídeo mais curto");
			}
			String output = Files.readString(log, StandardCharsets.UTF_8);
			if (process.exitValue() != 0) {
				throw new VideoException("Não conseguimos converter este vídeo. Tente outro formato", output);
			}
			return output;
		}
		catch (IOException ex) {
			throw new VideoException("Não conseguimos converter este vídeo agora", ex.getMessage());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new VideoException("A conversão foi interrompida", null);
		}
		finally {
			if (log != null) {
				try {
					Files.deleteIfExists(log);
				}
				catch (IOException ignored) {
				}
			}
		}
	}

	private static boolean works(String command) {
		try {
			Process process = new ProcessBuilder(command, "-version").redirectErrorStream(true)
				.redirectOutput(ProcessBuilder.Redirect.DISCARD)
				.start();
			return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
		}
		catch (IOException ex) {
			return false;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	record Probe(int durationMs, int width, int height) {
	}

	static class VideoException extends RuntimeException {

		private final String details;

		VideoException(String message) {
			this(message, null);
		}

		VideoException(String message, String details) {
			super(message);
			this.details = details;
		}

		String details() {
			return details;
		}

	}

}
