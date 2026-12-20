package com.questiverso.video;

import java.util.List;

record VideoConfigResponse(boolean enabled, long maxBytes, int maxSeconds, List<String> types) {
}
