-- Trava as categorias de estabelecimento na lista oficial (a mesma do enum EstablishmentCategory, no Java,
-- e de src/lib/categories.ts, no front). A aplicacao ja valida antes de gravar; esta constraint e a rede de
-- seguranca contra qualquer escrita que nao passe pela API (SQL manual, script, bug).
--
-- Se algum estabelecimento ainda tiver categoria fora da lista, a migration para aqui com uma mensagem que
-- diz quais sao. Corrija esses registros (UPDATE) e publique de novo. Nada e alterado nos dados existentes.
DO $$
DECLARE
    permitidas CONSTANT text[] := ARRAY['Brasileira', 'Marmita', 'Saudável', 'Vegetariana/Vegana', 'Massas', 'Carnes', 'Frutos do Mar', 'Japonesa', 'Chinesa', 'Árabe', 'Italiana', 'Lanches', 'Hambúrguer', 'Pizzaria', 'Pastel', 'Salgados', 'Hot Dog', 'Tapioca', 'Doces e Bolos', 'Açaí', 'Sorvetes', 'Padaria', 'Cafeteria'];
    invalidas  text;
BEGIN
    SELECT string_agg(DISTINCT category, ', ' ORDER BY category)
      INTO invalidas
      FROM establishments
     WHERE category <> ALL (permitidas);

    IF invalidas IS NOT NULL THEN
        RAISE EXCEPTION 'V7: existem estabelecimentos com categoria fora da lista oficial: %. Corrija esses registros e publique novamente.', invalidas;
    END IF;
END $$;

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
    'Tapioca',
    'Doces e Bolos',
    'Açaí',
    'Sorvetes',
    'Padaria',
    'Cafeteria'
    ));
