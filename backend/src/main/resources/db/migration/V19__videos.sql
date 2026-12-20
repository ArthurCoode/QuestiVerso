-- Vídeo nas quests. O navegador envia o arquivo direto para o armazenamento (R2), o servidor converte
-- para MP4 leve (H.264, até 1280 px, sem metadados como a localização) e gera a capa.
CREATE TABLE videos (
    id           UUID         PRIMARY KEY DEFAULT uuidv7(),
    owner_id     UUID         NOT NULL REFERENCES users (id),
    status       VARCHAR(12)  NOT NULL DEFAULT 'uploading'
                 CHECK (status IN ('uploading', 'processing', 'ready', 'failed')),
    content_type VARCHAR(30)  NOT NULL,
    declared_bytes BIGINT     NOT NULL CHECK (declared_bytes > 0),
    original_key VARCHAR(100),
    video_key    VARCHAR(100),
    poster_key   VARCHAR(100),
    size_bytes   BIGINT,
    duration_ms  INTEGER,
    width        INTEGER,
    height       INTEGER,
    captions     TEXT         CHECK (captions IS NULL OR length(captions) <= 100000),
    error        VARCHAR(200),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    ready_at     TIMESTAMPTZ,
    CHECK (status <> 'ready' OR (video_key IS NOT NULL AND poster_key IS NOT NULL))
);

CREATE INDEX ix_videos_owner_recent ON videos (owner_id, created_at DESC);

-- Uma quest tem imagem ou vídeo.
ALTER TABLE quests ADD COLUMN video_id UUID REFERENCES videos (id);
ALTER TABLE quests ADD CONSTRAINT quests_one_media CHECK (image_id IS NULL OR video_id IS NULL);
CREATE INDEX ix_quests_video ON quests (video_id) WHERE video_id IS NOT NULL;

-- Arquivos do vídeo apagado vão para a mesma lista de limpeza das imagens.
CREATE FUNCTION qv_video_to_trash() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO media_trash (storage_key)
    SELECT key FROM unnest(ARRAY[OLD.original_key, OLD.video_key, OLD.poster_key]) AS key
    WHERE key IS NOT NULL
    ON CONFLICT DO NOTHING;
    RETURN OLD;
END;
$$;

CREATE TRIGGER video_to_trash AFTER DELETE ON videos FOR EACH ROW EXECUTE FUNCTION qv_video_to_trash();

-- A moderação pode tirar só o vídeo de uma quest.
ALTER TABLE moderation_actions DROP CONSTRAINT moderation_actions_action_check;
ALTER TABLE moderation_actions ADD CONSTRAINT moderation_actions_action_check
    CHECK (action IN ('hide_content', 'restore_content', 'suspend_user', 'unsuspend_user', 'warn_user',
                      'auto_hide', 'kick_from_lab', 'revert_lab', 'end_lab', 'dismiss_report',
                      'remove_image', 'change_role', 'pick_daily', 'remove_video'));
