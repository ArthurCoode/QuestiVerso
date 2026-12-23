-- Áreas que faltavam: as mesmas 20 do ambiente de desenvolvimento passam a existir em produção.
INSERT INTO areas (slug, name) VALUES
    ('astronomia', 'Astronomia'),
    ('biologia', 'Biologia'),
    ('ciencia', 'Ciência'),
    ('computacao', 'Computação'),
    ('cosmologia', 'Cosmologia'),
    ('epistemologia', 'Epistemologia'),
    ('evolucao', 'Evolução'),
    ('filosofia', 'Filosofia'),
    ('fisica', 'Física'),
    ('historia', 'História'),
    ('neurociencia', 'Neurociência'),
    ('quimica', 'Química'),
    ('relatividade', 'Relatividade'),
    ('tecnologia', 'Tecnologia')
ON CONFLICT (slug) DO NOTHING;

-- A busca de quests também procura no texto da pergunta, não só no título.
CREATE INDEX ix_quests_context_search ON quests USING gin (qv_fold(context) gin_trgm_ops)
    WHERE hidden_at IS NULL AND deleted_at IS NULL;
