-- Busca de pessoas no Explorar, pelo @ ou pelo nome de exibição.
-- Usa o pg_trgm ativado na V5 para achar um pedaço do texto em qualquer posição sem ler a tabela inteira.

CREATE INDEX ix_users_username_search ON users USING gin (lower(username) gin_trgm_ops);
CREATE INDEX ix_users_display_name_search ON users USING gin (lower(display_name) gin_trgm_ops);
