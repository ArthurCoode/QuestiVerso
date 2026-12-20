-- Confirmação de e-mail e troca de senha por link enviado por e-mail.

-- Quando a pessoa abriu o link de confirmação. Quem já tinha conta antes desta versão conta como confirmado.
ALTER TABLE users ADD COLUMN email_verified_at TIMESTAMPTZ;
UPDATE users SET email_verified_at = created_at;

-- Links enviados por e-mail. Guardamos só o hash SHA-256 do código; o código em si vai apenas no e-mail.
-- Cada link vale uma vez (used_at) e até expires_at.
CREATE TABLE email_tokens (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    purpose    VARCHAR(20) NOT NULL CHECK (purpose IN ('verify_email', 'reset_password')),
    token_hash CHAR(64)    NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_email_tokens_hash ON email_tokens (token_hash);
CREATE INDEX ix_email_tokens_user ON email_tokens (user_id, purpose) WHERE used_at IS NULL;
CREATE INDEX ix_email_tokens_created ON email_tokens (created_at);
