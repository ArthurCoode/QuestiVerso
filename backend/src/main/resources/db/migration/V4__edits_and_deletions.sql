-- edited_at: última edição feita pelo autor, preenchida pela aplicação.
-- deleted_at: exclusão lógica feita pelo autor. hidden_at continua reservado à moderação.

ALTER TABLE quests
    ADD COLUMN edited_at  TIMESTAMPTZ,
    ADD COLUMN deleted_at TIMESTAMPTZ;

ALTER TABLE contributions
    ADD COLUMN edited_at  TIMESTAMPTZ,
    ADD COLUMN deleted_at TIMESTAMPTZ;

DROP INDEX ix_contributions_quest_level;

CREATE INDEX ix_contributions_quest_level ON contributions (quest_id, depth_level, think_count DESC)
    WHERE hidden_at IS NULL AND deleted_at IS NULL;
