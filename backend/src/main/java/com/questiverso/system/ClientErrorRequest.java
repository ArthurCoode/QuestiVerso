package com.questiverso.system;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record ClientErrorRequest(
		@NotBlank @Size(max = 500) String message,
		@Size(max = 100) String digest,
		@NotBlank @Size(max = 300) String path,
		@NotBlank @Pattern(regexp = "render|unhandled|rejection") String source) {
}
