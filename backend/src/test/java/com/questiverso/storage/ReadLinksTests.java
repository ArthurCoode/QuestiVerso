package com.questiverso.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

class ReadLinksTests {

	private static final String ENDPOINT = "https://conta.r2.cloudflarestorage.com";

	private static final AwsBasicCredentials CREDENTIALS = AwsBasicCredentials.create("chave", "segredo");

	private static final Instant WINDOW_START = Instant.parse("2026-12-22T15:30:00Z");

	@Test
	void theSignatureMatchesTheOfficialS3Presigner() throws InterruptedException {
		S3Presigner presigner = new S3Clients(ENDPOINT, "auto", "chave", "segredo").presigner();
		while (Instant.now().getNano() > 200_000_000) {
			Thread.sleep(5);
		}
		Instant now = Instant.now();
		URI official = URI.create(presigner.presignGetObject(presign -> presign.signatureDuration(ReadLinks.VALIDITY)
			.getObjectRequest(get -> get.bucket("questiverso").key("images/foto 1.jpg").responseCacheControl(ReadLinks.CACHE_CONTROL)))
			.url()
			.toString());
		URI ours = links(now).signAt("questiverso", "images/foto 1.jpg", now.truncatedTo(ChronoUnit.SECONDS));

		assertThat(ours.getHost()).isEqualTo(official.getHost());
		assertThat(ours.getRawPath()).isEqualTo("/questiverso/images/foto%201.jpg").isEqualTo(official.getRawPath());
		assertThat(query(ours)).isEqualTo(query(official));
		assertThat(query(ours)).containsEntry("X-Amz-Expires", "3600").containsKey("X-Amz-Signature");
	}

	@Test
	void theLinkIsSignedAtTheStartOfItsWindow() {
		URI link = links(WINDOW_START.plusSeconds(90)).sign("questiverso", "images/foto.jpg").url();

		assertThat(query(link)).containsEntry("X-Amz-Date", "20261222T153000Z");
	}

	@Test
	void theLinkStaysTheSameInsideAWindowAndChangesInTheNext() {
		BlobStore.ReadLink first = links(WINDOW_START.plusSeconds(1)).sign("questiverso", "images/foto.jpg");
		BlobStore.ReadLink later = links(WINDOW_START.plus(Duration.ofMinutes(29))).sign("questiverso", "images/foto.jpg");
		BlobStore.ReadLink next = links(WINDOW_START.plus(Duration.ofMinutes(30))).sign("questiverso", "images/foto.jpg");

		assertThat(later.url()).isEqualTo(first.url());
		assertThat(next.url()).isNotEqualTo(first.url());
		assertThat(first.fresh()).isEqualTo(Duration.ofMinutes(30).minusSeconds(1));
		assertThat(later.fresh()).isEqualTo(Duration.ofMinutes(1));
	}

	@Test
	void eachFileHasItsOwnLink() {
		ReadLinks links = links(WINDOW_START);

		assertThat(links.sign("questiverso", "images/a.jpg").url()).isNotEqualTo(links.sign("questiverso", "images/b.jpg").url());
	}

	@Test
	void anEndpointWithAPathKeepsIt() {
		ReadLinks links = new ReadLinks(URI.create("http://localhost:9090/s3/"), "auto", CREDENTIALS,
				Clock.fixed(WINDOW_START, ZoneOffset.UTC));

		assertThat(links.sign("questiverso", "images/a.jpg").url().getRawPath()).isEqualTo("/s3/questiverso/images/a.jpg");
	}

	private static ReadLinks links(Instant now) {
		return new ReadLinks(URI.create(ENDPOINT), "auto", CREDENTIALS, Clock.fixed(now, ZoneOffset.UTC));
	}

	private static Map<String, String> query(URI uri) {
		return Arrays.stream(uri.getRawQuery().split("&"))
			.map(pair -> pair.split("=", 2))
			.collect(Collectors.toMap(pair -> pair[0], pair -> pair.length > 1 ? pair[1] : "", (a, b) -> a, TreeMap::new));
	}

}
