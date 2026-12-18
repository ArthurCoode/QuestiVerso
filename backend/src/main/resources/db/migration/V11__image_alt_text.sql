-- Descrição da imagem de uma quest, lida por leitores de tela e usada por buscadores.
-- Opcional: quests antigas e quests sem imagem ficam com NULL.
ALTER TABLE quests ADD COLUMN image_alt VARCHAR(300);
