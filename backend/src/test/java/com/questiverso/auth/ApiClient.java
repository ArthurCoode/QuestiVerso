package com.questiverso.auth;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.jayway.jsonpath.JsonPath;

public class ApiClient {

	private final CookieManager cookies = new CookieManager();

	private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

	private final String baseUrl;

	private String csrfToken;

	private final java.util.Map<String, String> headers = new java.util.LinkedHashMap<>();

	public ApiClient(int port) {
		this.baseUrl = "http://localhost:" + port;
	}

	public static ApiClient loggedIn(int port, String username) {
		ApiClient client = new ApiClient(port).fetchCsrf();
		client.post("/api/auth/register", """
				{"username":"%s","email":"%s@example.com","password":"uma senha bem longa","displayName":"Ana",
				 "birthDate":"1990-05-20","acceptedTerms":true}""".formatted(username, username));
		HttpResponse<String> login = client.post("/api/auth/login", """
				{"email":"%s@example.com","password":"uma senha bem longa"}""".formatted(username));
		if (login.statusCode() != 200) {
			throw new IllegalStateException("Login failed: " + login.body());
		}
		return client.fetchCsrf();
	}

	public ApiClient withHeader(String name, String value) {
		headers.put(name, value);
		return this;
	}

	public ApiClient fetchCsrf() {
		csrfToken = JsonPath.read(get("/api/auth/csrf").body(), "$.token");
		return this;
	}

	public HttpResponse<String> get(String path) {
		return send(request(path).GET());
	}

	public HttpResponse<byte[]> getBytes(String path) {
		return getBytes(path, "Accept", "*/*");
	}

	public HttpResponse<byte[]> getBytes(String path, String header, String value) {
		try {
			return http.send(request(path).header(header, value).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
		}
		catch (java.io.IOException ex) {
			throw new java.io.UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

	public HttpResponse<String> post(String path, String json) {
		return sendWithCsrf(request(path).header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(json)));
	}

	public HttpResponse<String> put(String path, String json) {
		return sendWithCsrf(request(path).header("Content-Type", "application/json")
			.PUT(HttpRequest.BodyPublishers.ofString(json)));
	}

	public HttpResponse<String> upload(String path, String contentType, byte[] file) {
		String boundary = "----questiverso" + System.nanoTime();
		java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
		body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"imagem\"\r\n"
				+ "Content-Type: " + contentType + "\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
		body.writeBytes(file);
		body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
		return sendWithCsrf(request(path).header("Content-Type", "multipart/form-data; boundary=" + boundary)
			.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())));
	}

	public HttpResponse<String> putBytes(String path, String contentType, byte[] body) {
		return sendWithCsrf(request(path).header("Content-Type", contentType).PUT(HttpRequest.BodyPublishers.ofByteArray(body)));
	}

	public HttpResponse<String> put(String path) {
		return sendWithCsrf(request(path).PUT(HttpRequest.BodyPublishers.noBody()));
	}

	public HttpResponse<String> delete(String path) {
		return sendWithCsrf(request(path).DELETE());
	}

	public HttpResponse<String> delete(String path, String json) {
		return sendWithCsrf(request(path).header("Content-Type", "application/json")
			.method("DELETE", HttpRequest.BodyPublishers.ofString(json)));
	}

	private HttpResponse<String> sendWithCsrf(HttpRequest.Builder request) {
		if (csrfToken != null) {
			request.header("X-CSRF-TOKEN", csrfToken);
		}
		return send(request);
	}

	public String sessionCookie() {
		return cookies.getCookieStore()
			.getCookies()
			.stream()
			.filter(cookie -> cookie.getName().equals("SESSION"))
			.map(cookie -> cookie.getValue())
			.findFirst()
			.orElse(null);
	}

	private HttpRequest.Builder request(String path) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path));
		headers.forEach(request::header);
		return request;
	}

	private HttpResponse<String> send(HttpRequest.Builder request) {
		try {
			return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
		}
		catch (java.io.IOException ex) {
			throw new java.io.UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

}
