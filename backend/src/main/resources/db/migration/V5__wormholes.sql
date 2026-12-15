-- Busca de quests pelo título, usada para escolher o destino de um buraco de minhoca.
-- pg_trgm é uma extensão confiável: o dono do banco pode ativá-la sem ser superusuário.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX ix_quests_title_search ON quests USING gin (lower(title) gin_trgm_ops)
    WHERE hidden_at IS NULL AND deleted_at IS NULL;
