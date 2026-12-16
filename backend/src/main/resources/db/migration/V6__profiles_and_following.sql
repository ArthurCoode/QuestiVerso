-- Respostas de uma pessoa, das mais novas para as mais antigas: usadas no perfil e no feed "Seguindo".
-- Substitui o índice simples por autor, que este cobre.

DROP INDEX ix_contributions_author;

CREATE INDEX ix_contributions_author_recent ON contributions (author_id, id DESC)
    WHERE hidden_at IS NULL AND deleted_at IS NULL;

-- "Quem eu sigo", na ordem em que segui: lista de seguindo e feed "Seguindo".
CREATE INDEX ix_follows_follower_recent ON follows (follower_id, created_at DESC);
