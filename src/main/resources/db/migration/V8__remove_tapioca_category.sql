-- Remove a categoria "Tapioca" da lista oficial de categorias de estabelecimento (que passa a ter 22).
-- A lista continua sendo a mesma do enum EstablishmentCategory (Java) e de src/lib/categories.ts (front).
--
-- 1) Estabelecimentos que ainda estejam em "Tapioca" passam para "Lanches", a categoria mais proxima
--    (grupo "Lanches rapidos"). Depois e possivel reclassifica-los pelo painel de administracao.
-- 2) A constraint e recriada com as categorias que restaram.
--
-- Tudo acontece na mesma transacao (o Flyway faz isso no PostgreSQL): se algo falhar, nada e alterado.
-- Nao edite a V7: o Flyway guarda o checksum das migrations ja aplicadas. Mudancas viram migrations novas.
ALTER TABLE establishments DROP CONSTRAINT chk_establishments_category;

UPDATE establishments SET category = 'Lanches' WHERE category = 'Tapioca';

ALTER TABLE establishments
    ADD CONSTRAINT chk_establishments_category CHECK (category IN (
    'Brasileira',
    'Marmita',
    'Saudável',
    'Vegetariana/Vegana',
    'Massas',
    'Carnes',
    'Frutos do Mar',
    'Japonesa',
    'Chinesa',
    'Árabe',
    'Italiana',
    'Lanches',
    'Hambúrguer',
    'Pizzaria',
    'Pastel',
    'Salgados',
    'Hot Dog',
    'Doces e Bolos',
    'Açaí',
    'Sorvetes',
    'Padaria',
    'Cafeteria'
    ));
