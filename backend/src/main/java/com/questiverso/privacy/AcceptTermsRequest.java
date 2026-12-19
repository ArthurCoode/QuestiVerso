package com.questiverso.privacy;

import jakarta.validation.constraints.NotNull;

record AcceptTermsRequest(@NotNull(message = "Informe a versão dos termos") String version) {
}
