package com.questiverso.notification;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record NotificationSettings(@NotNull(message = "Informe a lista") @Size(max = 10, message = "Lista grande demais") List<String> muted) {
}
