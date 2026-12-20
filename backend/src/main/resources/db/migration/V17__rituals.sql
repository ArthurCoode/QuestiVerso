-- Rituais da comunidade: a Pergunta do dia e a Resposta mais pensada da semana.

-- Uma quest por dia (horário de Brasília). chosen_by vazio: sorteada entre as mais pensadas da semana.
CREATE TABLE daily_questions (
    day        DATE        PRIMARY KEY,
    quest_id   UUID        NOT NULL REFERENCES quests (id),
    chosen_by  UUID        REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_daily_questions_quest ON daily_questions (quest_id);

-- A resposta que mais recebeu "Me fez pensar" de segunda a domingo. week é a segunda-feira.
CREATE TABLE weekly_answers (
    week            DATE        PRIMARY KEY,
    contribution_id UUID        NOT NULL REFERENCES contributions (id),
    reactions       INTEGER     NOT NULL CHECK (reactions >= 1),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Ajuda a contar os "Me fez pensar" de uma semana.
CREATE INDEX ix_reactions_created ON reactions (created_at);

-- A moderação escolhe a Pergunta do dia.
ALTER TABLE moderation_actions DROP CONSTRAINT moderation_actions_action_check;
ALTER TABLE moderation_actions ADD CONSTRAINT moderation_actions_action_check
    CHECK (action IN ('hide_content', 'restore_content', 'suspend_user', 'unsuspend_user', 'warn_user',
                      'auto_hide', 'kick_from_lab', 'revert_lab', 'end_lab', 'dismiss_report',
                      'remove_image', 'change_role', 'pick_daily'));

-- Aviso para quem escreveu a resposta mais pensada da semana.
ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('new_contribution', 'new_angle', 'new_follower', 'new_link',
                    'lab_scheduled', 'lab_starting', 'reaction', 'moderation', 'weekly_answer'));
