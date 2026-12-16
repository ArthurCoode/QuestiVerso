package com.questiverso.quest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface QuestRepository extends JpaRepository<Quest, UUID>, JpaSpecificationExecutor<Quest> {

	@Query("SELECT q FROM Quest q WHERE q.id = :id AND q.hiddenAt IS NULL AND q.deletedAt IS NULL")
	Optional<Quest> findVisible(UUID id);

	@Query("""
			SELECT c.depthLevel AS level, count(c) AS total FROM Contribution c
			WHERE c.quest.id = :questId AND c.hiddenAt IS NULL AND c.deletedAt IS NULL GROUP BY c.depthLevel
			""")
	List<LevelCount> countContributionsByLevel(UUID questId);

	@Query("""
			SELECT c.quest.id AS questId, c.depthLevel AS level, count(c) AS total FROM Contribution c
			WHERE c.quest.id IN :questIds AND c.hiddenAt IS NULL AND c.deletedAt IS NULL
			GROUP BY c.quest.id, c.depthLevel
			""")
	List<QuestLevelCount> countContributionsByQuestAndLevel(Collection<UUID> questIds);

	@EntityGraph(attributePaths = { "author", "areas" })
	List<Quest> findByIdIn(Collection<UUID> ids);

	interface QuestLevelCount extends LevelCount {

		UUID getQuestId();

	}

	interface LevelCount {

		DepthLevel getLevel();

		long getTotal();

	}

}
