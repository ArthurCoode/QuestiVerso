-- Sino de notificações.

-- Tipos: resposta na sua quest, "Me fez pensar" na sua resposta, novo seguidor, buraco de minhoca ligado à sua quest,
-- laboratório começando (reservado) e decisão da moderação.
ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('new_contribution', 'new_angle', 'new_follower', 'new_link',
                    'lab_starting', 'reaction', 'moderation'));

-- Avisos parecidos se juntam enquanto não forem lidos ("Ana e mais 4 pessoas"):
-- actor_count conta quantas vezes o aviso se repetiu e actor_id guarda a pessoa mais recente.
ALTER TABLE notifications ADD COLUMN actor_count INTEGER NOT NULL DEFAULT 1 CHECK (actor_count >= 1);

-- Qual decisão a moderação tomou: hide_content, auto_hide, suspend_user, warn_user ou remove_image.
ALTER TABLE notifications ADD COLUMN detail VARCHAR(20);

CREATE UNIQUE INDEX ux_notifications_grouped ON notifications (user_id, type, target_type, target_id)
    WHERE read_at IS NULL AND type IN ('new_contribution', 'reaction');

CREATE INDEX ix_notifications_user_recent ON notifications (user_id, created_at DESC, id DESC);
CREATE INDEX ix_notifications_created ON notifications (created_at);

-- Tipos que a pessoa escolheu não receber. Avisos da moderação não podem ser desligados.
ALTER TABLE users ADD COLUMN muted_notifications TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE users ADD CONSTRAINT users_muted_notifications_check
    CHECK (muted_notifications <@ ARRAY['new_contribution', 'reaction', 'new_follower', 'new_link']::TEXT[]);
