-- Busca sem acentos, faxina de textos apagados e equipe de moderação.

-- unaccent é uma extensão confiável: o dono do banco pode ativá-la sem ser superusuário.
CREATE EXTENSION IF NOT EXISTS unaccent;

-- unaccent não é IMMUTABLE, e índice exige função IMMUTABLE. Esta versão fixa o dicionário, o que a torna segura.
CREATE FUNCTION qv_fold(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    RETURN lower(public.unaccent('public.unaccent'::regdictionary, $1));

-- Os índices de busca passam a ignorar acentos e maiúsculas ("fisica" acha "Física").
DROP INDEX ix_users_username_search;
DROP INDEX ix_users_display_name_search;
DROP INDEX ix_quests_title_search;
CREATE INDEX ix_users_username_search ON users USING gin (qv_fold(username) gin_trgm_ops);
CREATE INDEX ix_users_display_name_search ON users USING gin (qv_fold(display_name) gin_trgm_ops);
CREATE INDEX ix_quests_title_search ON quests USING gin (qv_fold(title) gin_trgm_ops)
    WHERE hidden_at IS NULL AND deleted_at IS NULL;

-- Quando o texto de uma quest ou resposta apagada foi apagado de vez (30 dias depois da exclusão).
ALTER TABLE quests ADD COLUMN purged_at TIMESTAMPTZ;
ALTER TABLE contributions ADD COLUMN purged_at TIMESTAMPTZ;

-- Ações novas: tirar só a imagem de uma quest ou de um perfil e mudar o papel de alguém na equipe.
ALTER TABLE moderation_actions DROP CONSTRAINT moderation_actions_action_check;
ALTER TABLE moderation_actions ADD CONSTRAINT moderation_actions_action_check
    CHECK (action IN ('hide_content', 'restore_content', 'suspend_user', 'unsuspend_user', 'warn_user',
                      'auto_hide', 'kick_from_lab', 'revert_lab', 'end_lab', 'dismiss_report',
                      'remove_image', 'change_role'));
