package com.questiverso.media;

import java.util.UUID;

record MediaResponse(UUID id, String url, int width, int height) {
}
