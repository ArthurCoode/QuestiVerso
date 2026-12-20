package com.questiverso.notification;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Size;

record MarkReadRequest(@Size(max = 100, message = "Marque no máximo 100 de uma vez") List<UUID> ids) {
}
