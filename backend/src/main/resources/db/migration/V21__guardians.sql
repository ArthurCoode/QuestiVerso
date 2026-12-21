-- Menores de idade (ECA Digital), parte 1: idade verificada, conta do responsável e controles de uso.
-- Tudo fica sem efeito enquanto MINORS_ENABLED=false.

-- Menor de 18 anos pela data de nascimento, no fuso de Brasília. Usada em todas as regras de menores.
CREATE FUNCTION qv_is_minor(birth DATE) RETURNS BOOLEAN
    LANGUAGE sql STABLE PARALLEL SAFE
    AS $$ SELECT birth > (now() AT TIME ZONE 'America/Sao_Paulo')::date - interval '18 years' $$;

-- Verificação de idade feita por um serviço externo. Não guardamos documento nem foto, só o resultado.
CREATE TABLE age_checks (
    id          UUID         PRIMARY KEY DEFAULT uuidv7(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider    VARCHAR(30)  NOT NULL,
    reference   VARCHAR(200),
    status      VARCHAR(10)  NOT NULL DEFAULT 'pending'
                CHECK (status IN ('pending', 'verified', 'rejected', 'expired')),
    adult       BOOLEAN,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    decided_at  TIMESTAMPTZ,
    CHECK (status <> 'verified' OR adult IS NOT NULL)
);

CREATE INDEX ix_age_checks_user ON age_checks (user_id, created_at DESC);
CREATE UNIQUE INDEX ux_age_checks_reference ON age_checks (provider, reference) WHERE reference IS NOT NULL;

ALTER TABLE users ADD COLUMN age_verified_at TIMESTAMPTZ;
ALTER TABLE users ADD COLUMN age_verified_adult BOOLEAN;

-- Vínculo entre a conta do menor e a do responsável, com os limites que o responsável escolhe.
-- Horário de descanso em horas de Brasília; NULL desliga.
CREATE TABLE guardian_links (
    minor_id          UUID         PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    guardian_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    linked_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    daily_minutes     SMALLINT     CHECK (daily_minutes BETWEEN 15 AND 480),
    rest_from         SMALLINT     DEFAULT 22 CHECK (rest_from BETWEEN 0 AND 23),
    rest_until        SMALLINT     DEFAULT 7 CHECK (rest_until BETWEEN 0 AND 23),
    approve_followers BOOLEAN      NOT NULL DEFAULT true,
    suspended_at      TIMESTAMPTZ,
    CHECK (minor_id <> guardian_id),
    CHECK ((rest_from IS NULL) = (rest_until IS NULL))
);

CREATE INDEX ix_guardian_links_guardian ON guardian_links (guardian_id);

-- Registro de tudo que aconteceu com a autorização, guardado como prova para a fiscalização.
CREATE TABLE consent_events (
    id          BIGSERIAL    PRIMARY KEY,
    minor_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    actor_id    UUID         REFERENCES users (id) ON DELETE SET NULL,
    kind        VARCHAR(20)  NOT NULL
                CHECK (kind IN ('requested', 'linked', 'refused', 'suspended', 'resumed', 'controls',
                                'adult', 'erased', 'age_verified', 'age_rejected')),
    detail      JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_consent_events_minor ON consent_events (minor_id, created_at);

-- Minutos de uso por dia (horário de Brasília), para o limite diário escolhido pelo responsável.
CREATE TABLE usage_days (
    user_id  UUID     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    day      DATE     NOT NULL,
    seconds  INTEGER  NOT NULL DEFAULT 0 CHECK (seconds >= 0),
    beat_at  TIMESTAMPTZ,
    PRIMARY KEY (user_id, day)
);

-- O convite por e-mail continua em guardian_consents; agora ele leva a pessoa a vincular a própria conta.
ALTER TABLE guardian_consents ADD COLUMN guardian_id UUID REFERENCES users (id) ON DELETE SET NULL;

ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('new_contribution', 'new_angle', 'new_follower', 'new_link',
                    'lab_scheduled', 'lab_starting', 'reaction', 'moderation', 'weekly_answer',
                    'follow_request', 'follow_accepted', 'guardian'));
