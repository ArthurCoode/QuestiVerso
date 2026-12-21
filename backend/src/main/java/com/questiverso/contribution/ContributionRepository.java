package com.questiverso.contribution;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ContributionRepository
		extends JpaRepository<Contribution, UUID>, JpaSpecificationExecutor<Contribution> {

	@Query("""
			SELECT c FROM Contribution c WHERE c.id = :id AND c.hiddenAt IS NULL AND c.deletedAt IS NULL
			AND c.quest.hiddenAt IS NULL AND c.quest.deletedAt IS NULL
			""")
	Optional<Contribution> findVisible(UUID id);

	@Query(nativeQuery = true, value = """
			SELECT DISTINCT ON (quest_id, depth_level) id FROM contributions c
			WHERE quest_id IN (:questIds) AND hidden_at IS NULL AND deleted_at IS NULL
			AND coalesce(qv_visible_to(c.author_id, CAST(:viewer AS uuid)), false)
			AND NOT EXISTS (SELECT 1 FROM user_blocks ub
			    WHERE (ub.blocker_id = CAST(:viewer AS uuid) AND ub.blocked_id = c.author_id)
			    OR (ub.blocker_id = c.author_id AND ub.blocked_id = CAST(:viewer AS uuid)))
			ORDER BY quest_id, depth_level, think_count DESC, id DESC
			""")
	List<UUID> findBestIdsPerLevel(Collection<UUID> questIds, UUID viewer);

	@EntityGraph(attributePaths = { "author", "sources" })
	List<Contribution> findByIdIn(Collection<UUID> ids);

}
