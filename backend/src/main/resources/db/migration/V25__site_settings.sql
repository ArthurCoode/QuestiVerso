CREATE TABLE site_setting_changes (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    key        VARCHAR(20) NOT NULL CHECK (key IN ('labs', 'registration', 'videos', 'review_media')),
    enabled    BOOLEAN     NOT NULL,
    changed_by UUID        REFERENCES users (id) ON DELETE SET NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_site_setting_changes_key ON site_setting_changes (key, changed_at DESC);
