-- Imagens enviadas pelas pessoas: a imagem de uma quest e a foto de perfil.
-- O servidor regrava toda imagem em JPEG antes de guardar, o que apaga metadados como a localização da foto.
-- Os bytes ficam no próprio banco: para o lançamento fechado, o backup do banco já cobre as imagens.
CREATE TABLE media (
    id           UUID         PRIMARY KEY DEFAULT uuidv7(),
    owner_id     UUID         NOT NULL REFERENCES users (id),
    purpose      VARCHAR(10)  NOT NULL CHECK (purpose IN ('quest', 'avatar')),
    content_type VARCHAR(20)  NOT NULL CHECK (content_type = 'image/jpeg'),
    width        INTEGER      NOT NULL CHECK (width > 0),
    height       INTEGER      NOT NULL CHECK (height > 0),
    bytes        BYTEA        NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Limite de envios por pessoa e limpeza das imagens que ninguém usou.
CREATE INDEX ix_media_owner_recent ON media (owner_id, created_at DESC);

-- Uma quest pode ter uma imagem; uma pessoa pode ter uma foto.
ALTER TABLE quests ADD COLUMN image_id UUID REFERENCES media (id);
ALTER TABLE users ADD COLUMN avatar_id UUID REFERENCES media (id);

CREATE INDEX ix_quests_image ON quests (image_id) WHERE image_id IS NOT NULL;
CREATE INDEX ix_users_avatar ON users (avatar_id) WHERE avatar_id IS NOT NULL;
