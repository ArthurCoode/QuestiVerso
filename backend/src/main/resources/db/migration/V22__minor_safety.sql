-- Menores de idade (ECA Digital), parte 2: quem vê o menor, mídia revisada antes, arquivos bloqueados e denúncias prioritárias.

-- Uma pessoa vê um menor (o nome, a foto, as respostas) só se for ele mesmo, se ele aceitou ser seguido por ela,
-- se ele segue ou pediu para seguir essa pessoa, se ela é o responsável ou se é da moderação.
CREATE FUNCTION qv_visible_to(person UUID, viewer UUID) RETURNS BOOLEAN
    LANGUAGE sql STABLE PARALLEL SAFE
    AS $$
    SELECT coalesce(person = viewer, false)
        OR NOT EXISTS (SELECT 1 FROM users u WHERE u.id = person AND qv_is_minor(u.birth_date))
        OR EXISTS (SELECT 1 FROM follows f WHERE f.followed_id = person AND f.follower_id = viewer)
        OR EXISTS (SELECT 1 FROM follows f WHERE f.follower_id = person AND f.followed_id = viewer)
        OR EXISTS (SELECT 1 FROM follow_requests r WHERE r.requester_id = person AND r.target_id = viewer)
        OR EXISTS (SELECT 1 FROM guardian_links g WHERE g.minor_id = person AND g.guardian_id = viewer)
        OR EXISTS (SELECT 1 FROM users m WHERE m.id = viewer AND m.role IN ('moderator', 'admin'))
    $$;

-- Imagens e vídeos enviados por menores esperam a moderação antes de aparecer para outras pessoas.
ALTER TABLE media ADD COLUMN review_status VARCHAR(10) NOT NULL DEFAULT 'approved'
    CHECK (review_status IN ('approved', 'pending', 'rejected'));
ALTER TABLE videos ADD COLUMN review_status VARCHAR(10) NOT NULL DEFAULT 'approved'
    CHECK (review_status IN ('approved', 'pending', 'rejected'));
CREATE INDEX ix_media_review ON media (created_at) WHERE review_status = 'pending';
CREATE INDEX ix_videos_review ON videos (created_at) WHERE review_status = 'pending';

-- Impressão digital (SHA-256) do arquivo original, para bloquear o mesmo arquivo se ele voltar.
ALTER TABLE media ADD COLUMN original_sha256 CHAR(64);
ALTER TABLE videos ADD COLUMN original_sha256 CHAR(64);

CREATE TABLE blocked_files (
    sha256      CHAR(64)     PRIMARY KEY,
    kind        VARCHAR(10)  NOT NULL CHECK (kind IN ('image', 'video')),
    reason      VARCHAR(20)  NOT NULL CHECK (reason IN ('minor_safety', 'sexual_content', 'other')),
    blocked_by  UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Laboratório que teve um menor na sala: denúncias dele vão para a fila prioritária e o replay não fica público.
ALTER TABLE labs ADD COLUMN had_minor BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE moderation_actions DROP CONSTRAINT moderation_actions_action_check;
ALTER TABLE moderation_actions ADD CONSTRAINT moderation_actions_action_check
    CHECK (action IN ('hide_content', 'restore_content', 'suspend_user', 'unsuspend_user', 'warn_user',
                      'auto_hide', 'kick_from_lab', 'revert_lab', 'end_lab', 'dismiss_report',
                      'remove_image', 'change_role', 'pick_daily', 'remove_video',
                      'approve_media', 'reject_media', 'block_file'));
