package com.questiverso.lab;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LabSocketOriginsTests {

	@Test
	void theSiteAlwaysOpensTheLab() {
		assertThat(LabSocketConfig.origins(new String[] { "" }, "https://questiverso.com.br"))
			.containsExactly("https://questiverso.com.br");
	}

	@Test
	void theSiteAddressKeepsOnlyItsOrigin() {
		assertThat(LabSocketConfig.origins(new String[0], "https://questiverso.com.br:8443/algum/caminho"))
			.containsExactly("https://questiverso.com.br:8443");
	}

	@Test
	void extraOriginsComeAfterTheSiteWithoutRepeating() {
		assertThat(LabSocketConfig.origins(
				new String[] { " https://www.questiverso.com.br ", "https://questiverso.com.br", " " },
				"https://questiverso.com.br"))
			.containsExactly("https://questiverso.com.br", "https://www.questiverso.com.br");
	}

	@Test
	void anInvalidSiteAddressIsIgnored() {
		assertThat(LabSocketConfig.origins(new String[] { "http://localhost:[*]" }, "não é endereço"))
			.containsExactly("http://localhost:[*]");
		assertThat(LabSocketConfig.origins(new String[] { "http://localhost:[*]" }, ""))
			.containsExactly("http://localhost:[*]");
	}

}
