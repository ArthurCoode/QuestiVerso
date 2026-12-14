-- Estrutura inicial do QuestiVerso. Documentação: docs/db.md
-- Não altere este arquivo depois de aplicado: crie uma nova migração (V2__...).

CREATE EXTENSION pgcrypto;

CREATE FUNCTION set_updated_at() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$;

-- ---------------------------------------------------------------------------
-- Usuários e relações
-- ---------------------------------------------------------------------------

CREATE TABLE users (
    id                 UUID         PRIMARY KEY DEFAULT uuidv7(),
    username           VARCHAR(30)  NOT NULL,
    email              VARCHAR(255) NOT NULL,
    password_hash      VARCHAR(255) NOT NULL,
    display_name       VARCHAR(60)  NOT NULL,
    bio                VARCHAR(300),
    birth_date         DATE         NOT NULL,
    is_verified_expert BOOLEAN      NOT NULL DEFAULT FALSE,
    expertise_area     VARCHAR(80),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    role               VARCHAR(10)  NOT NULL DEFAULT 'user'
                       CHECK (role IN ('user', 'moderator', 'admin')),
    suspended_until    TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_users_username ON users (lower(username));
CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE follows (
    follower_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    followed_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (follower_id, followed_id),
    CHECK (follower_id <> followed_id)
);

CREATE INDEX ix_follows_followed ON follows (followed_id);

CREATE TABLE user_blocks (
    blocker_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    blocked_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE TABLE guardian_consents (
    user_id        UUID         PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    guardian_name  VARCHAR(120) NOT NULL,
    guardian_email VARCHAR(255) NOT NULL,
    token_hash     VARCHAR(255) NOT NULL,
    consented_at   TIMESTAMPTZ,
    revoked_at     TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------------
-- Conteúdo
-- ---------------------------------------------------------------------------

CREATE TABLE quests (
    id           UUID         PRIMARY KEY DEFAULT uuidv7(),
    author_id    UUID         NOT NULL REFERENCES users (id),
    title        VARCHAR(200) NOT NULL,
    type         VARCHAR(20)  NOT NULL
                 CHECK (type IN ('how_why', 'paradox', 'what_if', 'counterfactual',
                                 'what_breaks', 'steelman', 'frontier')),
    status_badge VARCHAR(20)
                 CHECK (status_badge IN ('consensus', 'speculation', 'frontier', 'no_source')),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    context      TEXT,
    hidden_at    TIMESTAMPTZ
);

CREATE INDEX ix_quests_author_recent ON quests (author_id, id DESC);

CREATE TRIGGER trg_quests_updated_at
    BEFORE UPDATE ON quests
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE areas (
    slug VARCHAR(40) PRIMARY KEY,
    name VARCHAR(60) NOT NULL
);

INSERT INTO areas (slug, name) VALUES
    ('universo', 'Universo'),
    ('materia', 'Matéria'),
    ('tempo', 'Tempo'),
    ('mente', 'Mente'),
    ('matematica', 'Matemática'),
    ('historia-ciencia', 'História da ciência');

CREATE TABLE quest_areas (
    quest_id  UUID        NOT NULL REFERENCES quests (id) ON DELETE CASCADE,
    area_slug VARCHAR(40) NOT NULL REFERENCES areas (slug),
    PRIMARY KEY (quest_id, area_slug)
);

CREATE INDEX ix_quest_areas_area ON quest_areas (area_slug);

CREATE TABLE contributions (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    quest_id    UUID        NOT NULL REFERENCES quests (id),
    author_id   UUID        NOT NULL REFERENCES users (id),
    depth_level VARCHAR(10) NOT NULL
                CHECK (depth_level IN ('surface', 'orbit', 'deep_dive', 'abyss')),
    angle       VARCHAR(15) NOT NULL
                CHECK (angle IN ('physics', 'math', 'philosophy', 'history',
                                 'analogy', 'simulation', 'other')),
    body        TEXT        NOT NULL CHECK (length(body) >= 1 AND length(body) <= 20000),
    think_count INTEGER     NOT NULL DEFAULT 0 CHECK (think_count >= 0),
    hidden_at   TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_contributions_quest_level ON contributions (quest_id, depth_level, think_count DESC)
    WHERE hidden_at IS NULL;
CREATE INDEX ix_contributions_author ON contributions (author_id);

CREATE TRIGGER trg_contributions_updated_at
    BEFORE UPDATE ON contributions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE sources (
    id              UUID          PRIMARY KEY DEFAULT uuidv7(),
    contribution_id UUID          NOT NULL REFERENCES contributions (id) ON DELETE CASCADE,
    url             VARCHAR(2048) NOT NULL CHECK (url ~* '^https?://'),
    title           VARCHAR(300),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX ix_sources_contribution ON sources (contribution_id);

CREATE TABLE reactions (
    user_id         UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    contribution_id UUID        NOT NULL REFERENCES contributions (id) ON DELETE CASCADE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, contribution_id)
);

CREATE TABLE quest_links (
    from_quest_id UUID        NOT NULL REFERENCES quests (id) ON DELETE CASCADE,
    to_quest_id   UUID        NOT NULL REFERENCES quests (id) ON DELETE CASCADE,
    relation      VARCHAR(15) NOT NULL
                  CHECK (relation IN ('leads_to', 'related', 'prerequisite')),
    created_by    UUID        NOT NULL REFERENCES users (id),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (from_quest_id, to_quest_id),
    CHECK (from_quest_id <> to_quest_id)
);

CREATE INDEX ix_quest_links_to ON quest_links (to_quest_id);

CREATE TABLE daily_quests (
    day      DATE PRIMARY KEY,
    quest_id UUID NOT NULL REFERENCES quests (id)
);

-- ---------------------------------------------------------------------------
-- Laboratórios
-- ---------------------------------------------------------------------------

CREATE TABLE labs (
    id            UUID        PRIMARY KEY DEFAULT uuidv7(),
    quest_id      UUID        NOT NULL REFERENCES quests (id),
    host_id       UUID        NOT NULL REFERENCES users (id),
    moderator_id  UUID        REFERENCES users (id),
    type          VARCHAR(10) NOT NULL
                  CHECK (type IN ('explore', 'debate', 'build', 'solve')),
    status        VARCHAR(10) NOT NULL DEFAULT 'scheduled'
                  CHECK (status IN ('scheduled', 'live', 'ended')),
    allows_minors BOOLEAN     NOT NULL DEFAULT FALSE,
    started_at    TIMESTAMPTZ,
    ended_at      TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (NOT allows_minors OR moderator_id IS NOT NULL),
    CHECK (ended_at IS NULL OR (started_at IS NOT NULL AND ended_at >= started_at))
);

CREATE INDEX ix_labs_live ON labs (created_at) WHERE status = 'live';
CREATE INDEX ix_labs_quest ON labs (quest_id);

CREATE TABLE lab_participants (
    lab_id    UUID        NOT NULL REFERENCES labs (id) ON DELETE CASCADE,
    user_id   UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role      VARCHAR(10) NOT NULL DEFAULT 'viewer'
              CHECK (role IN ('host', 'speaker', 'viewer')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at   TIMESTAMPTZ,
    PRIMARY KEY (lab_id, user_id)
);

CREATE INDEX ix_lab_participants_user ON lab_participants (user_id);

CREATE TABLE lab_events (
    lab_id     UUID        NOT NULL REFERENCES labs (id) ON DELETE CASCADE,
    seq        BIGINT      NOT NULL,
    author_id  UUID        REFERENCES users (id),
    payload    BYTEA       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (lab_id, seq)
);

-- ---------------------------------------------------------------------------
-- Moderação e sistema
-- ---------------------------------------------------------------------------

CREATE TABLE reports (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    reporter_id UUID        NOT NULL REFERENCES users (id),
    target_type VARCHAR(15) NOT NULL
                CHECK (target_type IN ('user', 'quest', 'contribution', 'lab')),
    target_id   UUID        NOT NULL,
    reason      VARCHAR(20) NOT NULL
                CHECK (reason IN ('spam', 'harassment', 'misinformation',
                                  'sexual_content', 'minor_safety', 'other')),
    details     VARCHAR(1000),
    status      VARCHAR(12) NOT NULL DEFAULT 'open'
                CHECK (status IN ('open', 'reviewing', 'resolved', 'dismissed')),
    resolved_by UUID        REFERENCES users (id),
    resolved_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_reports_pending ON reports (created_at) WHERE status IN ('open', 'reviewing');
CREATE INDEX ix_reports_target ON reports (target_type, target_id);

CREATE TABLE moderation_actions (
    id           UUID        PRIMARY KEY DEFAULT uuidv7(),
    moderator_id UUID        NOT NULL REFERENCES users (id),
    action       VARCHAR(20) NOT NULL
                 CHECK (action IN ('hide_content', 'restore_content', 'suspend_user',
                                   'unsuspend_user', 'warn_user')),
    target_type  VARCHAR(15) NOT NULL
                 CHECK (target_type IN ('user', 'quest', 'contribution', 'lab')),
    target_id    UUID        NOT NULL,
    report_id    UUID        REFERENCES reports (id),
    note         VARCHAR(1000),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_moderation_target ON moderation_actions (target_type, target_id);

CREATE TABLE notifications (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type        VARCHAR(20) NOT NULL
                CHECK (type IN ('new_contribution', 'new_angle', 'new_follower',
                                'lab_starting', 'reaction', 'moderation')),
    actor_id    UUID        REFERENCES users (id) ON DELETE SET NULL,
    target_type VARCHAR(15),
    target_id   UUID,
    read_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_notifications_unread ON notifications (user_id, created_at DESC) WHERE read_at IS NULL;
