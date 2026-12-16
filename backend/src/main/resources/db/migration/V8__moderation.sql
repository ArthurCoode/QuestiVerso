-- A moderação pode esconder um laboratório, como já faz com quests e respostas.
ALTER TABLE labs ADD COLUMN hidden_at TIMESTAMPTZ;

-- Quem foi expulso de um laboratório não volta para ele.
ALTER TABLE lab_participants ADD COLUMN removed_at TIMESTAMPTZ;

-- Ações novas: esconder sozinho após várias denúncias, expulsar, voltar o quadro, encerrar e descartar.
-- O esconder automático não tem moderador; todas as outras ações têm.
ALTER TABLE moderation_actions ALTER COLUMN moderator_id DROP NOT NULL;
ALTER TABLE moderation_actions DROP CONSTRAINT moderation_actions_action_check;
ALTER TABLE moderation_actions ADD CONSTRAINT moderation_actions_action_check
    CHECK (action IN ('hide_content', 'restore_content', 'suspend_user', 'unsuspend_user', 'warn_user',
                      'auto_hide', 'kick_from_lab', 'revert_lab', 'end_lab', 'dismiss_report'));
ALTER TABLE moderation_actions ADD CONSTRAINT moderation_actions_moderator_check
    CHECK (moderator_id IS NOT NULL OR action = 'auto_hide');

CREATE INDEX ix_moderation_recent ON moderation_actions (created_at DESC);

-- Uma pessoa denuncia a mesma coisa uma vez enquanto a denúncia estiver aberta.
CREATE UNIQUE INDEX ux_reports_open_once ON reports (reporter_id, target_type, target_id)
    WHERE status IN ('open', 'reviewing');

-- Limite diário de denúncias por pessoa.
CREATE INDEX ix_reports_reporter_recent ON reports (reporter_id, created_at);

-- "Quem me bloqueou", usado para esconder conteúdo nos dois sentidos.
CREATE INDEX ix_user_blocks_blocked ON user_blocks (blocked_id);
