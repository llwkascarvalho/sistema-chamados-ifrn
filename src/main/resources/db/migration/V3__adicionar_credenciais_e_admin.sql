ALTER TABLE usuarios ADD COLUMN senha VARCHAR(100);
ALTER TABLE usuarios ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE usuarios SET senha = '$2a$10$sDmvxn.tumZHYCpkRoywj.U1a7xA2bXJEkA5x2vN2OZOvUeWGdZ8i', ativo = FALSE;
UPDATE usuarios SET ativo = TRUE
WHERE email IN ('ana.silva@example.com', 'bruno.souza@example.com',
                'carla.lima@example.com', 'diego.santos@example.com');

ALTER TABLE usuarios ALTER COLUMN senha SET NOT NULL;
ALTER TABLE usuarios DROP CONSTRAINT ck_usuarios_tipo;
ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_tipo
    CHECK (tipo IN ('ADMIN', 'SOLICITANTE', 'TECNICO'));
