-- Em instalações novas o Hibernate já cria as duas colunas opcionais.
-- Mantém a chave única por organização para os CPFs informados.
SET @ajuste_vendedores = IF(
    EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'sellers'
          AND column_name IN ('cpf', 'email') AND is_nullable = 'NO'
    ),
    'ALTER TABLE sellers MODIFY COLUMN cpf VARCHAR(14) NULL, MODIFY COLUMN email VARCHAR(150) NULL',
    'SELECT 1'
);
PREPARE ajustar_vendedores FROM @ajuste_vendedores;
EXECUTE ajustar_vendedores;
DEALLOCATE PREPARE ajustar_vendedores;
