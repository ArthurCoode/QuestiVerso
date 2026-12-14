package com.questiverso.quest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface QuestRepository extends JpaRepository<Quest, UUID>, JpaSpecificationExecutor<Quest> {

	Optional<Quest> findByIdAndHiddenAtIsNull(UUID id);

	@Query("""
			SELECT c.depthLevel AS level, count(c) AS total FROM Contribution c
			WHERE c.quest.id = :questId AND c.hiddenAt IS NULL GROUP BY c.depthLevel
			""")
	List<LevelCount> countContributionsByLevel(UUID questId);

	interface LevelCount {

		DepthLevel getLevel();

		long getTotal();

	}

}
