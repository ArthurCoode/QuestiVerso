package com.questiverso.guardian;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MinorAccessTests {

	@Test
	void restingCrossesMidnight() {
		assertThat(MinorAccess.resting(22, 7, 23)).isTrue();
		assertThat(MinorAccess.resting(22, 7, 3)).isTrue();
		assertThat(MinorAccess.resting(22, 7, 7)).isFalse();
		assertThat(MinorAccess.resting(22, 7, 12)).isFalse();
		assertThat(MinorAccess.resting(13, 15, 14)).isTrue();
		assertThat(MinorAccess.resting(13, 15, 15)).isFalse();
		assertThat(MinorAccess.resting(null, null, 3)).isFalse();
	}

	@Test
	void invitesHideMostOfTheEmail() {
		assertThat(GuardianInvites.mask("rita.souza@example.com")).isEqualTo("r••••••@example.com");
		assertThat(GuardianInvites.mask("r@example.com")).isEqualTo("r@example.com");
	}

}
