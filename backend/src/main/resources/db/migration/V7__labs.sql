-- Título opcional do laboratório; sem ele, a tela usa o título da quest.
ALTER TABLE labs ADD COLUMN title VARCHAR(120);

-- "Continuar daqui": de qual laboratório e de qual ponto do replay esta sala nasceu.
ALTER TABLE labs ADD COLUMN forked_from_lab_id UUID REFERENCES labs (id) ON DELETE SET NULL;
ALTER TABLE labs ADD COLUMN forked_at_seq BIGINT;

-- Cada pessoa abre no máximo um laboratório ao vivo por vez.
CREATE UNIQUE INDEX ux_labs_live_host ON labs (host_id) WHERE status = 'live';
