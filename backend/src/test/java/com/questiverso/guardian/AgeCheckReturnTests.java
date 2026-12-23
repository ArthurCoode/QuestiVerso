package com.questiverso.guardian;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AgeCheckReturnTests {

	@Test
	void acceptsPagesOfTheSite() {
		assertThat(AgeChecks.validReturnTo("/responsavel")).isTrue();
		assertThat(AgeChecks.validReturnTo("/autorizar?codigo=abc-123")).isTrue();
	}

	@Test
	void refusesAddressesThatLeaveTheSiteOrBreakTheLink() {
		assertThat(AgeChecks.validReturnTo(null)).isFalse();
		assertThat(AgeChecks.validReturnTo("responsavel")).isFalse();
		assertThat(AgeChecks.validReturnTo("https://outro.example")).isFalse();
		assertThat(AgeChecks.validReturnTo("//outro.example")).isFalse();
		assertThat(AgeChecks.validReturnTo("/\\outro.example")).isFalse();
		assertThat(AgeChecks.validReturnTo("/pagina com espaço")).isFalse();
		assertThat(AgeChecks.validReturnTo("/" + "a".repeat(300))).isFalse();
	}

}
