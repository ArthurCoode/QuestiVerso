-- Laboratório 2.0: agendar com data e hora, lembrete para quem pediu e replay no feed.

-- Quando o laboratório está marcado para começar e quando quem abriu foi lembrado.
ALTER TABLE labs ADD COLUMN scheduled_for TIMESTAMPTZ;
ALTER TABLE labs ADD COLUMN host_reminded_at TIMESTAMPTZ;

-- Agendado sem ninguém abrir em até 2 horas, ou cancelado por quem marcou: 'canceled'.
ALTER TABLE labs DROP CONSTRAINT labs_status_check;
ALTER TABLE labs ADD CONSTRAINT labs_status_check CHECK (status IN ('scheduled', 'live', 'ended', 'canceled'));
ALTER TABLE labs ADD CONSTRAINT labs_scheduled_has_time CHECK (status <> 'scheduled' OR scheduled_for IS NOT NULL);

CREATE INDEX ix_labs_scheduled ON labs (scheduled_for) WHERE status = 'scheduled';

-- Replays recentes para o feed: laboratórios encerrados, do mais novo para o mais antigo.
CREATE INDEX ix_labs_ended ON labs (ended_at DESC) WHERE status = 'ended' AND hidden_at IS NULL;

-- Quem pediu "Me avise" num laboratório agendado.
CREATE TABLE lab_reminders (
    lab_id     UUID        NOT NULL REFERENCES labs (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (lab_id, user_id)
);

CREATE INDEX ix_lab_reminders_user ON lab_reminders (user_id);

-- Novo aviso: alguém que você segue agendou um laboratório. 'lab_starting' passa a ser usado:
-- o laboratório começou (para quem segue e para quem pediu "Me avise") ou chegou a hora de abrir (para quem marcou).
ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('new_contribution', 'new_angle', 'new_follower', 'new_link',
                    'lab_scheduled', 'lab_starting', 'reaction', 'moderation'));

ALTER TABLE users DROP CONSTRAINT users_muted_notifications_check;
ALTER TABLE users ADD CONSTRAINT users_muted_notifications_check
    CHECK (muted_notifications <@ ARRAY['new_contribution', 'reaction', 'new_follower', 'new_link',
                                        'lab_scheduled', 'lab_starting']::TEXT[]);
