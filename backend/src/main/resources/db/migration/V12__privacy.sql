-- LGPD: registra qual versão dos Termos de Uso e da Política de Privacidade cada pessoa aceitou e quando.
-- Contas antigas ficam sem aceite e confirmam a versão atual no próximo acesso.
ALTER TABLE users
    ADD COLUMN terms_version     VARCHAR(20),
    ADD COLUMN terms_accepted_at TIMESTAMPTZ,
    ADD CONSTRAINT users_terms_check CHECK ((terms_version IS NULL) = (terms_accepted_at IS NULL));

-- Conta excluída: a linha continua para não quebrar denúncias e histórico da moderação,
-- mas nome, e-mail, data de nascimento e senha são trocados por valores sem significado.
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMPTZ;
