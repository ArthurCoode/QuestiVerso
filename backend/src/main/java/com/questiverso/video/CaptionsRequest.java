package com.questiverso.video;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record CaptionsRequest(@NotBlank(message = "Envie a legenda") @Size(max = 100_000, message = "Use uma legenda de até 100 KB") String text) {
}
