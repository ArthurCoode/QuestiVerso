package com.questiverso.notification;

import java.util.List;

record NotificationPageResponse(List<NotificationResponse> items, String nextCursor, long unread) {
}
