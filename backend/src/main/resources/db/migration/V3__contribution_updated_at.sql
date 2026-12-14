-- updated_at passa a indicar edição do conteúdo. Reações (think_count) e moderação (hidden_at) não o alteram.

DROP TRIGGER trg_contributions_updated_at ON contributions;

CREATE TRIGGER trg_contributions_updated_at
    BEFORE UPDATE OF body, depth_level, angle ON contributions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
