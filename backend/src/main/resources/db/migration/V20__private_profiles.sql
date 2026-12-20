-- Perfil privado: quem não segue não vê as quests da pessoa nem as listas de seguidores.
-- Seguir um perfil privado vira um pedido, que a dona do perfil aceita ou recusa.
ALTER TABLE users ADD COLUMN private_profile BOOLEAN NOT NULL DEFAULT false;
CREATE INDEX ix_users_private ON users (id) WHERE private_profile;

CREATE TABLE follow_requests (
    requester_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    target_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (requester_id, target_id),
    CHECK (requester_id <> target_id)
);

CREATE INDEX ix_follow_requests_target ON follow_requests (target_id, created_at DESC);

ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('new_contribution', 'new_angle', 'new_follower', 'new_link',
                    'lab_scheduled', 'lab_starting', 'reaction', 'moderation', 'weekly_answer',
                    'follow_request', 'follow_accepted'));

ALTER TABLE users DROP CONSTRAINT users_muted_notifications_check;
ALTER TABLE users ADD CONSTRAINT users_muted_notifications_check
    CHECK (muted_notifications <@ ARRAY['new_contribution', 'reaction', 'new_follower', 'new_link',
                                        'lab_scheduled', 'lab_starting', 'follow_request']::TEXT[]);

-- Menores de idade (ECA Digital): o consentimento do responsável chega por um link de e-mail.
-- O recurso fica desligado até a revisão jurídica; enquanto isso, a idade mínima continua 18 anos.
ALTER TABLE guardian_consents ADD COLUMN expires_at TIMESTAMPTZ;
CREATE UNIQUE INDEX ux_guardian_consents_token ON guardian_consents (token_hash);
