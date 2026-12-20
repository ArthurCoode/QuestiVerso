package com.questiverso.video;

import java.util.Map;
import java.util.UUID;

record VideoUpload(UUID id, String url, Map<String, String> headers, boolean direct, long maxBytes, int maxSeconds) {
}
