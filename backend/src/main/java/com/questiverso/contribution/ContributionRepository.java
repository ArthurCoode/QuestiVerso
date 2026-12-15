package com.questiverso.contribution;

import java.util.Optional;
import java.util.UUID;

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

}
