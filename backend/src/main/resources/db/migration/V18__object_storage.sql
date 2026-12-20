-- Imagens fora do banco: com o armazenamento de arquivos ligado (Cloudflare R2 ou outro compatível com S3),
-- os bytes vão para lá e o banco guarda só a chave. Sem ele, tudo continua como antes, com os bytes aqui.
ALTER TABLE media ALTER COLUMN bytes DROP NOT NULL;
ALTER TABLE media ADD COLUMN storage_key VARCHAR(100);
ALTER TABLE media ADD COLUMN size_bytes INTEGER;
UPDATE media SET size_bytes = octet_length(bytes);
ALTER TABLE media ALTER COLUMN size_bytes SET NOT NULL;
ALTER TABLE media ADD CONSTRAINT media_has_content CHECK (bytes IS NOT NULL OR storage_key IS NOT NULL);

-- Imagens que ainda estão no banco e precisam ser copiadas para o armazenamento.
CREATE INDEX ix_media_in_database ON media (created_at) WHERE storage_key IS NULL;

-- Quando uma imagem guardada fora do banco é apagada (de qualquer jeito), a chave entra nesta lista
-- e uma rotina apaga o arquivo no armazenamento. Assim nenhum caminho de exclusão esquece o arquivo.
CREATE TABLE media_trash (
    storage_key VARCHAR(100) PRIMARY KEY,
    deleted_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE FUNCTION qv_media_to_trash() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.storage_key IS NOT NULL THEN
        INSERT INTO media_trash (storage_key) VALUES (OLD.storage_key) ON CONFLICT DO NOTHING;
    END IF;
    RETURN OLD;
END;
$$;

CREATE TRIGGER media_to_trash AFTER DELETE ON media FOR EACH ROW EXECUTE FUNCTION qv_media_to_trash();
