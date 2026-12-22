-- O Hibernate cria as tabelas, restrições e índices antes desta carga.
-- Não sobrescreve os dados de organizações já cadastradas.
INSERT INTO organizations (
    corporate_name, trade_name, cnpj, state_registration, municipal_registration,
    zip_code, street, number, district, city, state, status,
    proposal_prefix, contract_prefix, created_at, updated_at
)
SELECT 'TOP POWER ENGENHARIA LTDA ME', 'TOP POWER ENGENHARIA', '13.433.616/0001-06',
       '671.137.811.110', '29764.01-6', '13170-700', 'AVENIDA REBOUCAS', '4465',
       'RES. VECCON', 'SUMARE', 'SP', 'ATIVO', 'PT', 'CT', NOW(6), NOW(6)
WHERE NOT EXISTS (SELECT 1 FROM organizations WHERE cnpj = '13.433.616/0001-06');

INSERT INTO organizations (
    corporate_name, trade_name, cnpj, state_registration, municipal_registration,
    zip_code, street, number, district, city, state, status,
    proposal_prefix, contract_prefix, created_at, updated_at
)
SELECT 'TOP POWER MATERIAIS LTDA ME', 'TOP POWER MATERIAIS', '59.530.698/0001-08',
       '671.700.534.116', '62965010', '13171-456', 'RUA JOAO RAVAGNANI', '36',
       'JARDIM RESIDENCIAL RAVAGNANI', 'SUMARE', 'SP', 'ATIVO', 'PL', 'CL', NOW(6), NOW(6)
WHERE NOT EXISTS (SELECT 1 FROM organizations WHERE cnpj = '59.530.698/0001-08');
