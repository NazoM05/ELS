-- =====================================================================
-- Novas colunas da tabela PRODUTO (sintaxe aceita pelo H2 e pelo PostgreSQL).
-- O Hibernate (ddl-auto=update) já cria as colunas a partir da entidade;
-- os ALTER abaixo garantem o mesmo esquema em bancos que já existiam e
-- não fazem nada quando a coluna já está lá (IF NOT EXISTS).
-- =====================================================================
ALTER TABLE produto ADD COLUMN IF NOT EXISTS status BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cor VARCHAR(50);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS colecao VARCHAR(40);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS imagem_frente VARCHAR(255);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS imagem_costas VARCHAR(255);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS imagem_modelo VARCHAR(255);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS imagem_guia_tamanhos VARCHAR(255);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS categoria VARCHAR(20);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS genero VARCHAR(20);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS outlet BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS desconto_outlet INTEGER;

-- Cartões salvos: o token do Asaas era único na tabela inteira, mas no sandbox o mesmo cartão gera o mesmo token em
-- contas diferentes (e a 2ª conta não conseguia salvar). Agora é único por conta (uk_cartao_salvo_usuario_token, na entidade).
ALTER TABLE cartao_salvo DROP CONSTRAINT IF EXISTS ukf2hbpqiprlysaghfqvyv1f401;
ALTER TABLE cartao_salvo DROP CONSTRAINT IF EXISTS cartao_salvo_asaas_token_key;

-- =====================================================================
-- Carga inicial. INSERT ... WHERE NOT EXISTS: só cria o produto que ainda não existe (o nome é único).
-- Produto que já está no banco NÃO é alterado: preço, status, cor etc. editados pelo admin sobrevivem a
-- reinícios. Funciona no H2 e no PostgreSQL. status alterna TRUE/FALSE na ordem da lista.
-- =====================================================================
INSERT INTO produto (nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero)
SELECT v.* FROM (VALUES
    ('Manto Imortal Tricolor', 'P,M,G,GG', 79.90, 'Poliéster', 'manto-imortal-tricolor-v2.png', 'manto-imortal-tricolor-costas.png', TRUE, '#0d80bf', 'CAMISETA', 'UNISSEX'),
    ('Camisa Militar', 'PP,P,M,G,GG,XG', 24.90, 'Algodão', 'camisa-militar.png', 'camisa-militar-costas.png', TRUE, 'Verde Militar', 'CAMISA', 'MASCULINO'),
    ('Camisa Polo Listrada', 'PP,P,M,G,GG,XG', 39.90, 'Algodão', 'camisa-polo-listrada.png', 'camisa-polo-listrada-costas.png', FALSE, 'Azul Marinho', 'CAMISA', 'MASCULINO'),
    ('Camiseta Básica Branca', 'PP,P,M,G,GG,XG', 19.90, 'Algodão', 'camiseta-basica-branca.png', 'camiseta-basica-branca-costas.png', TRUE, 'Branco', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Estampa Floral', 'PP,P,M,G,GG,XG', 29.90, 'Malha', 'camiseta-estampa-floral.png', 'camiseta-estampa-floral-costas.png', FALSE, 'Rosa Claro', 'CAMISETA', 'FEMININO'),
    ('Camiseta Oversized Preta', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-preta.png', 'camiseta-oversized-preta-costas.png', TRUE, 'Preto', 'CAMISETA', 'UNISSEX'),
    ('Regata Fitness', 'PP,P,M,G,GG,XG', 22.90, 'Poliéster', 'regata-fitness.png', 'regata-fitness-costas.png', FALSE, 'Grafite', 'CAMISETA', 'UNISSEX'),
    ('Blusa de Moletom Cinza', 'PP,P,M,G,GG,XG', 69.90, 'Moletom', 'blusa-de-moletom-cinza.png', 'blusa-de-moletom-cinza-costas.png', TRUE, 'Cinza', 'MOLETOM', 'UNISSEX'),
    ('Moletom com Capuz Rosa', 'PP,P,M,G,GG,XG', 84.90, 'Moletom', 'moletom-com-capuz-rosa.png', 'moletom-com-capuz-rosa-costas.png', FALSE, 'Rosa', 'MOLETOM', 'FEMININO'),
    ('Jaqueta Jeans', 'PP,P,M,G,GG,XG', 119.90, 'Jeans', 'jaqueta-jeans.png', 'jaqueta-jeans-costas.png', TRUE, 'Azul Jeans', 'JAQUETA', 'UNISSEX'),
    ('Jaqueta Corta-Vento', 'PP,P,M,G,GG,XG', 89.90, 'Poliéster', 'jaqueta-corta-vento.png', 'jaqueta-corta-vento-costas.png', FALSE, 'Verde Petróleo', 'JAQUETA', 'MASCULINO'),
    ('Calça Jeans Skinny', '36,38,40,42,44,46', 99.90, 'Jeans', 'calca-jeans-skinny.png', 'calca-jeans-skinny-costas.png', TRUE, 'Azul Escuro', 'CALCA', 'FEMININO'),
    ('Calça Jeans Reta', '36,38,40,42,44,46', 109.90, 'Jeans', 'calca-jeans-reta.png', 'calca-jeans-reta-costas.png', FALSE, 'Azul Jeans Escuro', 'CALCA', 'MASCULINO'),
    ('Calça Jogger', 'PP,P,M,G,GG,XG', 59.90, 'Moletom', 'calca-jogger.png', 'calca-jogger-costas.png', TRUE, 'Cinza Chumbo', 'CALCA', 'UNISSEX'),
    ('Calça Alfaiataria Preta', '36,38,40,42,44,46', 94.90, 'Viscose', 'calca-alfaiataria-preta.png', 'calca-alfaiataria-preta-costas.png', FALSE, 'Preto', 'CALCA', 'FEMININO'),
    ('Bermuda Cargo', '36,38,40,42,44,46', 54.90, 'Sarja', 'bermuda-cargo.png', 'bermuda-cargo-costas.png', TRUE, 'Caqui', 'BERMUDA', 'MASCULINO'),
    ('Bermuda Jeans', '36,38,40,42,44,46', 49.90, 'Jeans', 'bermuda-jeans.png', 'bermuda-jeans-costas.png', FALSE, 'Azul Jeans', 'BERMUDA', 'MASCULINO'),
    ('Short Saia Plissado', 'PP,P,M,G,GG,XG', 34.90, 'Poliéster', 'short-saia-plissado.png', 'short-saia-plissado-costas.png', TRUE, 'Lilás', 'SAIA', 'FEMININO'),
    ('Saia Midi Floral', 'PP,P,M,G,GG,XG', 57.90, 'Viscose', 'saia-midi-floral.png', 'saia-midi-floral-costas.png', FALSE, 'Pêssego', 'SAIA', 'FEMININO'),
    ('Vestido Midi Rosa', 'PP,P,M,G,GG,XG', 79.90, 'Viscose', 'vestido-midi-rosa.png', 'vestido-midi-rosa-costas.png', TRUE, 'Rosa', 'VESTIDO', 'FEMININO'),
    ('Vestido Curto Listrado', 'PP,P,M,G,GG,XG', 64.90, 'Malha', 'vestido-curto-listrado.png', 'vestido-curto-listrado-costas.png', FALSE, 'Rosa e Branco', 'VESTIDO', 'FEMININO'),
    ('Cropped Canelado', 'PP,P,M,G,GG,XG', 27.90, 'Canelado', 'cropped-canelado.png', 'cropped-canelado-costas.png', TRUE, 'Bege', 'BLUSA', 'FEMININO'),
    ('Cardigan de Tricô', 'PP,P,M,G,GG,XG', 74.90, 'Tricô', 'cardigan-de-trico.png', 'cardigan-de-trico-costas.png', FALSE, 'Caramelo', 'BLUSA', 'FEMININO'),
    ('Camisa Social Branca', 'PP,P,M,G,GG,XG', 64.90, 'Algodão', 'camisa-social-branca.png', 'camisa-social-branca-costas.png', TRUE, 'Branco', 'CAMISA', 'MASCULINO'),
    ('Camisa Xadrez Flanela', 'PP,P,M,G,GG,XG', 52.90, 'Flanela', 'camisa-xadrez-flanela.png', 'camisa-xadrez-flanela-costas.png', FALSE, 'Vermelho', 'CAMISA', 'UNISSEX'),
    ('Camiseta Oversized Azul Claro', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-azul-claro.png', 'camiseta-oversized-azul-claro-costas.png', TRUE, 'Azul Claro', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Azul Marinho', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-azul-marinho.png', 'camiseta-oversized-azul-marinho-costas.png', TRUE, 'Azul Marinho', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Bege com Bolso', 'PP,P,M,G,GG,XG', 46.90, 'Algodão', 'camiseta-oversized-bege-bolso.png', 'camiseta-oversized-bege-bolso-costas.png', TRUE, 'Bege', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Branca', 'PP,P,M,G,GG,XG', 42.90, 'Algodão', 'camiseta-oversized-branca.png', 'camiseta-oversized-branca-costas.png', TRUE, 'Branco', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Cinza Mescla', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-cinza-mescla.png', 'camiseta-oversized-cinza-mescla-costas.png', TRUE, 'Cinza Mescla', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Listrada', 'PP,P,M,G,GG,XG', 47.90, 'Algodão', 'camiseta-oversized-listrada.png', 'camiseta-oversized-listrada-costas.png', TRUE, 'Listrado', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Off-White', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-off-white.png', 'camiseta-oversized-off-white-costas.png', TRUE, 'Off-white', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Rosa Bebê', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-rosa-bebe.png', 'camiseta-oversized-rosa-bebe-costas.png', TRUE, 'Rosa Bebê', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Street Preta', 'PP,P,M,G,GG,XG', 49.90, 'Algodão', 'camiseta-oversized-street-preta.png', 'camiseta-oversized-street-preta-costas.png', TRUE, 'Preto', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Verde Militar', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-verde-militar.png', 'camiseta-oversized-verde-militar-costas.png', TRUE, 'Verde Militar', 'CAMISETA', 'UNISSEX'),
    ('Camiseta Oversized Vinho', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-oversized-vinho.png', 'camiseta-oversized-vinho-costas.png', TRUE, 'Vinho', 'CAMISETA', 'UNISSEX'),
    ('Moletom Oversized com Capuz Cinza', 'PP,P,M,G,GG,XG', 89.90, 'Moletom', 'moletom-oversized-capuz-cinza.png', 'moletom-oversized-capuz-cinza-costas.png', TRUE, 'Cinza', 'MOLETOM', 'UNISSEX'),
    ('Moletom Oversized com Capuz Off-White', 'PP,P,M,G,GG,XG', 89.90, 'Moletom', 'moletom-oversized-capuz-off-white.png', 'moletom-oversized-capuz-off-white-costas.png', TRUE, 'Off-white', 'MOLETOM', 'UNISSEX'),
    ('Moletom Oversized Preto', 'PP,P,M,G,GG,XG', 84.90, 'Moletom', 'moletom-oversized-preto.png', 'moletom-oversized-preto-costas.png', TRUE, 'Preto', 'MOLETOM', 'UNISSEX'),
    ('Moletom Oversized Verde Oliva', 'PP,P,M,G,GG,XG', 89.90, 'Moletom', 'moletom-oversized-verde-oliva.png', 'moletom-oversized-verde-oliva-costas.png', TRUE, 'Verde Oliva', 'MOLETOM', 'UNISSEX')
) AS v(nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero)
WHERE NOT EXISTS (SELECT 1 FROM produto p WHERE p.nome = v.nome);

-- =====================================================================
-- Coleção Tricolor e coleção Urban Culture Oversized
-- Produtos de coleção só aparecem na página da coleção (menu lateral), nunca na Home/Outlet.
-- Ficam antes do estoque e do guia de tamanhos para receberem os dois já na primeira carga.
-- Pode rodar várias vezes: só insere produtos ausentes, sem duplicar nem sobrescrever.
-- =====================================================================
INSERT INTO produto (nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero, colecao)
SELECT v.* FROM (VALUES
    ('Manto Imortal Tricolor II', 'P,M,G,GG', 79.90, 'Poliéster', 'manto-imortal-tricolor-ii.png', 'manto-imortal-tricolor-ii-costas.png', TRUE, 'Branco', 'CAMISETA', 'UNISSEX', 'TRICOLOR'),
    ('Manto Imortal Tricolor III', 'P,M,G,GG', 79.90, 'Poliéster', 'manto-imortal-tricolor-iii.png', 'manto-imortal-tricolor-iii-costas.png', TRUE, 'Preto', 'CAMISETA', 'UNISSEX', 'TRICOLOR'),
    -- Linha esportiva Tricolor (regata, calças, bermudas de jogador, bonés e corta-ventos)
    ('Regata de Treino Tricolor', 'PP,P,M,G,GG,XG', 49.90, 'Poliéster', 'regata-treino-tricolor.png', 'regata-treino-tricolor-costas.png', TRUE, 'Azul', 'CAMISETA', 'UNISSEX', 'TRICOLOR'),
    ('Calça Esportiva Tricolor Preta', '36,38,40,42,44,46', 89.90, 'Poliéster', 'calca-esportiva-tricolor-preta.png', 'calca-esportiva-tricolor-preta-costas.png', TRUE, 'Preto', 'CALCA', 'UNISSEX', 'TRICOLOR'),
    ('Calça Esportiva Tricolor Azul', '36,38,40,42,44,46', 94.90, 'Poliéster', 'calca-esportiva-tricolor-azul.png', 'calca-esportiva-tricolor-azul-costas.png', TRUE, 'Azul', 'CALCA', 'UNISSEX', 'TRICOLOR'),
    ('Calça Esportiva Tricolor Branca', '36,38,40,42,44,46', 89.90, 'Poliéster', 'calca-esportiva-tricolor-branca.png', 'calca-esportiva-tricolor-branca-costas.png', TRUE, 'Branco', 'CALCA', 'UNISSEX', 'TRICOLOR'),
    ('Bermuda Jogador Tricolor Branca', '36,38,40,42,44,46', 54.90, 'Poliéster', 'bermuda-jogador-tricolor-branca.png', 'bermuda-jogador-tricolor-branca-costas.png', TRUE, 'Branco', 'BERMUDA', 'UNISSEX', 'TRICOLOR'),
    ('Bermuda Jogador Tricolor Preta', '36,38,40,42,44,46', 54.90, 'Poliéster', 'bermuda-jogador-tricolor-preta.png', 'bermuda-jogador-tricolor-preta-costas.png', TRUE, 'Preto', 'BERMUDA', 'UNISSEX', 'TRICOLOR'),
    ('Bermuda Jogador Tricolor Azul', '36,38,40,42,44,46', 54.90, 'Poliéster', 'bermuda-jogador-tricolor-azul.png', 'bermuda-jogador-tricolor-azul-costas.png', TRUE, 'Azul', 'BERMUDA', 'UNISSEX', 'TRICOLOR'),
    ('Boné Aba Curva Tricolor Azul', 'Único', 39.90, 'Sarja', 'bone-aba-curva-tricolor-azul.png', 'bone-aba-curva-tricolor-azul-costas.png', TRUE, 'Azul', 'ACESSORIOS', 'UNISSEX', 'TRICOLOR'),
    ('Boné Aba Reta Tricolor Preto', 'Único', 44.90, 'Sarja', 'bone-aba-reta-tricolor-preto.png', 'bone-aba-reta-tricolor-preto-costas.png', TRUE, 'Preto', 'ACESSORIOS', 'UNISSEX', 'TRICOLOR'),
    ('Boné Trucker Tricolor Branco', 'Único', 42.90, 'Poliéster e Tela', 'bone-trucker-tricolor-branco.png', 'bone-trucker-tricolor-branco-costas.png', TRUE, 'Branco', 'ACESSORIOS', 'UNISSEX', 'TRICOLOR'),
    ('Corta-Vento Tricolor Preto', 'PP,P,M,G,GG,XG', 119.90, 'Poliéster', 'corta-vento-tricolor-preto.png', 'corta-vento-tricolor-preto-costas.png', TRUE, 'Preto', 'JAQUETA', 'UNISSEX', 'TRICOLOR'),
    ('Corta-Vento Tricolor Azul', 'PP,P,M,G,GG,XG', 124.90, 'Poliéster', 'corta-vento-tricolor-azul.png', 'corta-vento-tricolor-azul-costas.png', TRUE, 'Azul', 'JAQUETA', 'UNISSEX', 'TRICOLOR'),
    ('Corta-Vento Tricolor Branco com Capuz', 'PP,P,M,G,GG,XG', 129.90, 'Poliéster', 'corta-vento-tricolor-branco.png', 'corta-vento-tricolor-branco-costas.png', TRUE, 'Branco', 'JAQUETA', 'UNISSEX', 'TRICOLOR'),
    ('Camiseta Oversized Urban Culture Preta', 'PP,P,M,G,GG,XG', 54.90, 'Algodão', 'camiseta-oversized-urban-culture-preta-v2.png', 'camiseta-oversized-urban-culture-preta-v2-costas.png', TRUE, 'Preto', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Oversized Urban Culture Off-White', 'PP,P,M,G,GG,XG', 54.90, 'Algodão', 'camiseta-oversized-urban-culture-off-white-v2.png', 'camiseta-oversized-urban-culture-off-white-v2-costas.png', TRUE, 'Off-white', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Oversized Urban Culture Chumbo', 'PP,P,M,G,GG,XG', 54.90, 'Algodão', 'camiseta-oversized-urban-culture-chumbo-v2.png', 'camiseta-oversized-urban-culture-chumbo-v2-costas.png', TRUE, 'Cinza Chumbo', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Oversized Urban Culture Azul Marinho', 'PP,P,M,G,GG,XG', 54.90, 'Algodão', 'camiseta-oversized-urban-culture-azul-marinho-v2.png', 'camiseta-oversized-urban-culture-azul-marinho-v2-costas.png', TRUE, 'Azul Marinho', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Moletom Oversized Urban Culture Preto', 'PP,P,M,G,GG,XG', 94.90, 'Moletom', 'moletom-oversized-urban-culture-preto.png', 'moletom-oversized-urban-culture-preto-costas.png', TRUE, 'Preto', 'MOLETOM', 'UNISSEX', 'URBAN_CULTURE'),
    ('Moletom Oversized Urban Culture Off-White', 'PP,P,M,G,GG,XG', 94.90, 'Moletom', 'moletom-oversized-urban-culture-off-white.png', 'moletom-oversized-urban-culture-off-white-costas.png', TRUE, 'Off-white', 'MOLETOM', 'UNISSEX', 'URBAN_CULTURE'),
    -- Nazo Urban Culture: boné, moletom, camiseta e corta-vento (2026-12-06)
    ('Boné Aba Reta Urban Culture Preto', 'Único', 49.90, 'Sarja', 'bone-aba-reta-urban-culture-preto-v2.png', 'bone-aba-reta-urban-culture-preto-v2-costas.png', TRUE, 'Preto', 'ACESSORIOS', 'UNISSEX', 'URBAN_CULTURE'),
    ('Moletom Streets Are Our Park Mescla', 'PP,P,M,G,GG,XG', 99.90, 'Moletom', 'moletom-streets-are-our-park-mescla-v2.png', 'moletom-streets-are-our-park-mescla-v2-costas.png', TRUE, 'Cinza Mescla', 'MOLETOM', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Oversized Skate Create Repeat Off-White', 'PP,P,M,G,GG,XG', 59.90, 'Algodão', 'camiseta-oversized-skate-create-repeat-off-white-v2.png', 'camiseta-oversized-skate-create-repeat-off-white-v2-costas.png', TRUE, 'Off-white', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Corta-Vento Anorak Urban Culture Preto', 'PP,P,M,G,GG,XG', 129.90, 'Poliéster', 'corta-vento-anorak-urban-culture-preto-v2.png', 'corta-vento-anorak-urban-culture-preto-v2-costas.png', TRUE, 'Preto', 'JAQUETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Boné Dad Hat NZ Off-White', 'Único', 54.90, 'Sarja', 'bone-dad-hat-nz-off-white.png', 'bone-dad-hat-nz-off-white-costas.png', TRUE, 'Off-white', 'ACESSORIOS', 'UNISSEX', 'URBAN_CULTURE'),
    ('Moletom A Rua É Nossa Bordô', 'PP,P,M,G,GG,XG', 109.90, 'Moletom', 'moletom-a-rua-e-nossa-bordo.png', 'moletom-a-rua-e-nossa-bordo-costas.png', TRUE, 'Bordô', 'MOLETOM', 'UNISSEX', 'URBAN_CULTURE'),
    -- Nazo Urban Culture: anoraks, calças cargo, boné, moletom e camiseta (2026-12-06)
    ('Corta-Vento Anorak Nazo Tags Verde Militar', 'PP,P,M,G,GG,XG', 134.90, 'Poliéster', 'corta-vento-anorak-nazo-tags-verde-militar.png', 'corta-vento-anorak-nazo-tags-verde-militar-costas.png', TRUE, 'Verde Militar', 'JAQUETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Calça Cargo A Rua É Nossa Caqui', '36,38,40,42,44,46', 139.90, 'Sarja', 'calca-cargo-a-rua-e-nossa-caqui.png', 'calca-cargo-a-rua-e-nossa-caqui-costas.png', TRUE, 'Caqui', 'CALCA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Boné Dad Hat Nazo Preto', 'Único', 54.90, 'Sarja', 'bone-dad-hat-nazo-preto.png', 'bone-dad-hat-nazo-preto-costas.png', TRUE, 'Preto', 'ACESSORIOS', 'UNISSEX', 'URBAN_CULTURE'),
    ('Moletom Culture From The Streets Chumbo', 'PP,P,M,G,GG,XG', 104.90, 'Moletom', 'moletom-culture-from-the-streets-chumbo.png', 'moletom-culture-from-the-streets-chumbo-costas.png', TRUE, 'Cinza Chumbo', 'MOLETOM', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Oversized No Signal Off-White', 'PP,P,M,G,GG,XG', 59.90, 'Algodão', 'camiseta-oversized-no-signal-off-white.png', 'camiseta-oversized-no-signal-off-white-costas.png', TRUE, 'Off-white', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Corta-Vento Nazo Blueprint Verde Floresta', 'PP,P,M,G,GG,XG', 139.90, 'Poliéster', 'corta-vento-nazo-blueprint-verde-floresta.png', 'corta-vento-nazo-blueprint-verde-floresta-costas.png', TRUE, 'Verde Floresta', 'JAQUETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Calça Cargo Jeans Nazo Preta', '36,38,40,42,44,46', 149.90, 'Jeans', 'calca-cargo-jeans-nazo-preta.png', 'calca-cargo-jeans-nazo-preta-costas.png', TRUE, 'Preto', 'CALCA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Calça Jogger Cargo Tática Nazo Grafite', 'PP,P,M,G,GG,XG', 129.90, 'Ripstop', 'calca-jogger-cargo-tatica-nazo-grafite.png', 'calca-jogger-cargo-tatica-nazo-grafite-costas.png', TRUE, 'Grafite', 'CALCA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Oversized Nature Cards Verde Floresta', 'PP,P,M,G,GG,XG', 59.90, 'Algodão', 'camiseta-oversized-nature-cards-verde-floresta.png', 'camiseta-oversized-nature-cards-verde-floresta-costas.png', TRUE, 'Verde Floresta', 'CAMISETA', 'UNISSEX', 'URBAN_CULTURE'),
    ('Camiseta Clark Portaluppi Azul', 'PP,P,M,G,GG,XG', 69.90, 'Algodão', 'camiseta-clark-portaluppi-azul.png', 'camiseta-clark-portaluppi-azul-costas.png', TRUE, 'Azul', 'CAMISETA', 'UNISSEX', 'TRICOLOR'),
    ('Camiseta Clark Portaluppi Branca', 'PP,P,M,G,GG,XG', 69.90, 'Algodão', 'camiseta-clark-portaluppi-branca.png', 'camiseta-clark-portaluppi-branca-costas.png', TRUE, 'Branco', 'CAMISETA', 'UNISSEX', 'TRICOLOR'),
    ('Camiseta Clark Portaluppi Preta', 'PP,P,M,G,GG,XG', 69.90, 'Algodão', 'camiseta-clark-portaluppi-preta.png', 'camiseta-clark-portaluppi-preta-costas.png', TRUE, 'Preto', 'CAMISETA', 'UNISSEX', 'TRICOLOR')
) AS v(nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero, colecao)
WHERE NOT EXISTS (SELECT 1 FROM produto p WHERE p.nome = v.nome);

-- =====================================================================
-- OUTLET: peças de fim de estoque (máx. 16), com desconto e poucas unidades por tamanho.
-- outlet = TRUE faz o produto aparecer só na página Outlet; desconto_outlet é a porcentagem.
-- O estoque baixo (1 a 5 por tamanho) é definido na mesma carga de estoque, mais abaixo.
-- =====================================================================
INSERT INTO produto (nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero, outlet, desconto_outlet)
SELECT v.* FROM (VALUES
    ('Jaqueta Corta-Vento Vermelha', 'PP,P,M,G,GG,XG', 89.90, 'Poliéster', 'jaqueta-corta-vento-vermelha.png', 'jaqueta-corta-vento-vermelha-costas.png', TRUE, 'Vermelho', 'JAQUETA', 'MASCULINO', TRUE, 30),
    ('Jaqueta Corta-Vento Azul Royal', 'PP,P,M,G,GG,XG', 89.90, 'Poliéster', 'jaqueta-corta-vento-azul-royal.png', 'jaqueta-corta-vento-azul-royal-costas.png', TRUE, 'Azul Royal', 'JAQUETA', 'MASCULINO', TRUE, 35),
    ('Jaqueta Jeans Preta', 'PP,P,M,G,GG,XG', 119.90, 'Jeans', 'jaqueta-jeans-preta.png', 'jaqueta-jeans-preta-costas.png', TRUE, 'Preto', 'JAQUETA', 'UNISSEX', TRUE, 40),
    ('Bermuda Jeans Preta', '36,38,40,42,44,46', 49.90, 'Jeans', 'bermuda-jeans-preta.png', 'bermuda-jeans-preta-costas.png', TRUE, 'Preto', 'BERMUDA', 'MASCULINO', TRUE, 30),
    ('Bermuda Cargo Verde', '36,38,40,42,44,46', 54.90, 'Sarja', 'bermuda-cargo-verde.png', 'bermuda-cargo-verde-costas.png', TRUE, 'Verde', 'BERMUDA', 'MASCULINO', TRUE, 25),
    ('Short Saia Plissado Azul Marinho', 'PP,P,M,G,GG,XG', 34.90, 'Poliéster', 'short-saia-plissado-azul-marinho.png', 'short-saia-plissado-azul-marinho-costas.png', TRUE, 'Azul Marinho', 'SAIA', 'FEMININO', TRUE, 40),
    ('Cropped Canelado Preto', 'PP,P,M,G,GG,XG', 27.90, 'Canelado', 'cropped-canelado-preto.png', 'cropped-canelado-preto-costas.png', TRUE, 'Preto', 'BLUSA', 'FEMININO', TRUE, 50),
    ('Cardigan de Tricô Verde', 'PP,P,M,G,GG,XG', 74.90, 'Tricô', 'cardigan-de-trico-verde.png', 'cardigan-de-trico-verde-costas.png', TRUE, 'Verde', 'BLUSA', 'FEMININO', TRUE, 35),
    ('Vestido Midi Azul', 'PP,P,M,G,GG,XG', 79.90, 'Viscose', 'vestido-midi-azul.png', 'vestido-midi-azul-costas.png', TRUE, 'Azul', 'VESTIDO', 'FEMININO', TRUE, 45),
    ('Moletom com Capuz Lilás', 'PP,P,M,G,GG,XG', 84.90, 'Moletom', 'moletom-com-capuz-lilas.png', 'moletom-com-capuz-lilas-costas.png', TRUE, 'Lilás', 'MOLETOM', 'FEMININO', TRUE, 30),
    ('Camisa Militar Preta', 'PP,P,M,G,GG,XG', 24.90, 'Algodão', 'camisa-militar-preta.png', 'camisa-militar-preta-costas.png', TRUE, 'Preto', 'CAMISA', 'MASCULINO', TRUE, 20),
    ('Regata Fitness Ciano', 'PP,P,M,G,GG,XG', 22.90, 'Poliéster', 'regata-fitness-ciano.png', 'regata-fitness-ciano-costas.png', TRUE, 'Grafite', 'CAMISETA', 'UNISSEX', TRUE, 25),
    ('Calça Jogger Verde Oliva', 'PP,P,M,G,GG,XG', 59.90, 'Moletom', 'calca-jogger-verde-oliva.png', 'calca-jogger-verde-oliva-costas.png', TRUE, 'Verde Oliva', 'CALCA', 'UNISSEX', TRUE, 30),
    ('Blusa de Moletom Bordô', 'PP,P,M,G,GG,XG', 69.90, 'Moletom', 'blusa-de-moletom-bordo.png', 'blusa-de-moletom-bordo-costas.png', TRUE, 'Bordô', 'MOLETOM', 'UNISSEX', TRUE, 40),
    ('Camiseta Básica Preta', 'PP,P,M,G,GG,XG', 19.90, 'Algodão', 'camiseta-basica-preta.png', 'camiseta-basica-preta-costas.png', TRUE, 'Preto', 'CAMISETA', 'UNISSEX', TRUE, 20),
    ('Camisa Social Azul Claro', 'PP,P,M,G,GG,XG', 64.90, 'Algodão', 'camisa-social-azul-claro.png', 'camisa-social-azul-claro-costas.png', TRUE, 'Azul Claro', 'CAMISA', 'MASCULINO', TRUE, 35)
) AS v(nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero, outlet, desconto_outlet)
WHERE NOT EXISTS (SELECT 1 FROM produto p WHERE p.nome = v.nome);

-- O primeiro manto (azul, preto e branco) passa a fazer parte da coleção Tricolor.
UPDATE produto SET colecao = 'TRICOLOR' WHERE nome = 'Manto Imortal Tricolor' AND colecao IS NULL;

-- Peças lançadas em 2026-12-06: data de cadastro para o selo "Novo" (só preenche se estiver vazia).
UPDATE produto SET criado_em = TIMESTAMP '2026-12-06 00:00:00' WHERE criado_em IS NULL AND nome IN (
    'Boné Aba Reta Urban Culture Preto',
    'Moletom Streets Are Our Park Mescla',
    'Camiseta Oversized Skate Create Repeat Off-White',
    'Corta-Vento Anorak Urban Culture Preto',
    'Boné Dad Hat NZ Off-White',
    'Moletom A Rua É Nossa Bordô',
    'Corta-Vento Anorak Nazo Tags Verde Militar',
    'Calça Cargo A Rua É Nossa Caqui',
    'Boné Dad Hat Nazo Preto',
    'Moletom Culture From The Streets Chumbo',
    'Camiseta Oversized No Signal Off-White',
    'Corta-Vento Nazo Blueprint Verde Floresta',
    'Calça Cargo Jeans Nazo Preta',
    'Calça Jogger Cargo Tática Nazo Grafite',
    'Camiseta Oversized Nature Cards Verde Floresta',
    'Camiseta Clark Portaluppi Azul',
    'Camiseta Clark Portaluppi Branca',
    'Camiseta Clark Portaluppi Preta');

-- ACESSORIOS fica sem guia (a galeria simplesmente não mostra a 4ª miniatura).
    

-- =====================================================================
-- Coleção Vice City
-- Produtos da coleção fornecidos em files.zip. As imagens (frente e costas) ficam em static/img.
-- Produtos com colecao = VICE_CITY só aparecem na página da coleção (menu lateral).
-- Pode rodar várias vezes: só insere produtos ausentes, sem duplicar nem sobrescrever.
-- =====================================================================
INSERT INTO produto (nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero, colecao)
SELECT v.* FROM (VALUES
    ('Camiseta Neon Sunset', 'PP,P,M,G,GG,XG', 39.90, 'Algodão', 'camiseta-neon-sunset.png', 'camiseta-neon-sunset-costas.png', TRUE, 'Roxo Noturno', 'CAMISETA', 'UNISSEX', 'VICE_CITY'),
    ('Camiseta Palmeiras Miami', 'PP,P,M,G,GG,XG', 42.90, 'Algodão', 'camiseta-palmeiras-miami.png', 'camiseta-palmeiras-miami-costas.png', FALSE, 'Turquesa Neon', 'CAMISETA', 'UNISSEX', 'VICE_CITY'),
    ('Camisa Havaiana Hibisco', 'PP,P,M,G,GG,XG', 64.90, 'Viscose', 'camisa-havaiana-hibisco.png', 'camisa-havaiana-hibisco-costas.png', TRUE, 'Rosa Flamingo', 'CAMISA', 'UNISSEX', 'VICE_CITY'),
    ('Regata Ocean Drive', 'PP,P,M,G,GG,XG', 27.90, 'Poliéster', 'regata-ocean-drive.png', 'regata-ocean-drive-costas.png', FALSE, 'Turquesa e Rosa', 'CAMISETA', 'UNISSEX', 'VICE_CITY'),
    ('Moletom Neon Nights', 'PP,P,M,G,GG,XG', 89.90, 'Moletom', 'moletom-neon-nights.png', 'moletom-neon-nights-costas.png', TRUE, 'Roxo Noturno', 'MOLETOM', 'UNISSEX', 'VICE_CITY'),
    ('Jaqueta Bomber Flamingo', 'PP,P,M,G,GG,XG', 129.90, 'Poliéster', 'jaqueta-bomber-flamingo.png', 'jaqueta-bomber-flamingo-costas.png', FALSE, 'Rosa Flamingo', 'JAQUETA', 'UNISSEX', 'VICE_CITY'),
    ('Jaqueta Corta-Vento Sunset', 'PP,P,M,G,GG,XG', 99.90, 'Poliéster', 'jaqueta-corta-vento-sunset.png', 'jaqueta-corta-vento-sunset-costas.png', TRUE, 'Laranja Pôr do Sol', 'JAQUETA', 'UNISSEX', 'VICE_CITY'),
    ('Calça Jogger Sunset', '36,38,40,42,44,46', 72.90, 'Moletom', 'calca-jogger-sunset.png', 'calca-jogger-sunset-costas.png', FALSE, 'Roxo Noturno', 'CALCA', 'UNISSEX', 'VICE_CITY'),
    ('Bermuda Tropical Neon', '36,38,40,42,44,46', 59.90, 'Poliéster', 'bermuda-tropical-neon.png', 'bermuda-tropical-neon-costas.png', TRUE, 'Azul Noite', 'BERMUDA', 'UNISSEX', 'VICE_CITY'),
    ('Bermuda Jeans Neon', '36,38,40,42,44,46', 64.90, 'Jeans', 'bermuda-jeans-neon.png', 'bermuda-jeans-neon-costas.png', FALSE, 'Azul Néon', 'BERMUDA', 'UNISSEX', 'VICE_CITY'),
    ('Vestido Midi Coral Beach', 'PP,P,M,G,GG,XG', 84.90, 'Viscose', 'vestido-midi-coral-beach.png', 'vestido-midi-coral-beach-costas.png', TRUE, 'Coral', 'VESTIDO', 'UNISSEX', 'VICE_CITY'),
    ('Vestido Curto Sunset Stripes', 'PP,P,M,G,GG,XG', 69.90, 'Malha', 'vestido-curto-sunset-stripes.png', 'vestido-curto-sunset-stripes-costas.png', FALSE, 'Degradê Sunset', 'VESTIDO', 'UNISSEX', 'VICE_CITY'),
    ('Cropped Canelado Turquesa', 'PP,P,M,G,GG,XG', 31.90, 'Canelado', 'cropped-canelado-turquesa.png', 'cropped-canelado-turquesa-costas.png', TRUE, 'Turquesa Neon', 'BLUSA', 'UNISSEX', 'VICE_CITY'),
    ('Saia Midi Hibisco Noite', 'PP,P,M,G,GG,XG', 61.90, 'Viscose', 'saia-midi-hibisco-noite.png', 'saia-midi-hibisco-noite-costas.png', FALSE, 'Roxo e Rosa', 'SAIA', 'UNISSEX', 'VICE_CITY'),
    ('Camiseta Retrô 86', 'PP,P,M,G,GG,XG', 44.90, 'Algodão', 'camiseta-retro-86.png', 'camiseta-retro-86-costas.png', TRUE, 'Branco Off-White', 'CAMISETA', 'UNISSEX', 'VICE_CITY')
) AS v(nome, tamanho, preco, tipo, imagem_frente, imagem_costas, status, cor, categoria, genero, colecao)
WHERE NOT EXISTS (SELECT 1 FROM produto p WHERE p.nome = v.nome);

    -- (Removido: um UPDATE aqui apagava o CPF de todas as contas a cada inicialização.)

    -- Contas (admin, cliente de teste, separador): NÃO são mais criadas aqui. Antes este arquivo recriava
    -- 'admin', 'user' e 'separador' com uma senha de teste conhecida a cada startup. Agora o primeiro
    -- administrador vem das variáveis ADMIN_INICIAL_EMAIL / ADMIN_INICIAL_SENHA (AdministradorInicial.java)
    -- e as demais contas são criadas pelo cadastro e pela tela de usuários do admin.

    -- Bancos que já existiam: desativa qualquer conta que ainda use o hash da senha de teste antiga.
    -- (Não apaga: a conta pode ter pedidos. Para reativar, defina uma senha nova pelo banco e ative a conta.)
    UPDATE USUARIO SET ativo = FALSE
     WHERE senha = '$2a$10$oz8mJWjsca2yd5hdU5pvzO123repm3JNyZ9fxbFzMs5wVaaccsiZG';

    -- Migração do perfil antigo (ROLE_GESTOR -> ROLE_SEPARADOR) para bancos H2 persistentes já existentes.
    UPDATE USUARIO SET role = 'ROLE_SEPARADOR' WHERE role = 'ROLE_GESTOR';
    UPDATE USUARIO SET username = 'separador', nome = 'Separador'
     WHERE username = 'gestor' AND role = 'ROLE_SEPARADOR'
       AND NOT EXISTS (SELECT 1 FROM (SELECT username FROM USUARIO) u2 WHERE u2.username = 'separador');

-- =====================================================================
-- ESTOQUE E GUIA DE TAMANHOS: ficam NO FIM do arquivo, depois de TODAS as cargas de produtos
-- (inclusive os da coleção Vice City). Antes ficavam no meio e os produtos criados depois
-- deles nasciam sem estoque e sem guia de tamanhos num banco novo.
-- =====================================================================
-- =====================================================================
-- ESTOQUE POR TAMANHO. Uma linha em PRODUTO_ESTOQUE para cada tamanho que o produto
-- oferece (coluna tamanho, separada por vírgula). Sem quantidade fixa: o valor é
-- calculado a partir do id e da posição do tamanho, então cada peça tem estoques
-- diferentes (alguns baixos, para a tela de visualização mostrar o alerta).
-- Pode rodar mais de uma vez: só cria o que falta, sem alterar quantidades existentes.
-- Rodar depois da carga dos produtos.
-- =====================================================================
-- Estoque v3 (2026-11-25): aplicado UMA vez por banco. O marcador fica em SEED_CONTROLE; depois dele,
-- o seed só INSERE tamanhos ausentes e nunca sobrescreve quantidades (baixas de vendas e ajustes do admin
-- sobrevivem a reinícios). Regras da carga:
--   * Linha: MOD(id*7 + ordem*5, 24) + 2 (2 a 25 unidades); Outlet: 1 a 5 unidades.
--   * Alguns tamanhos ficam ESGOTADOS (0): MOD(id*5 + ordem*3, 7) = 0 -> no máximo um tamanho por produto
--     (os tamanhos de uma mesma grade têm ordens consecutivas); tamanho 'Único' nunca zera.
CREATE TABLE IF NOT EXISTS seed_controle (chave VARCHAR(80) PRIMARY KEY);

DELETE FROM produto_estoque
 WHERE NOT EXISTS (SELECT 1 FROM seed_controle WHERE chave = 'estoque-v3');

INSERT INTO produto_estoque (produto_id, tamanho, quantidade)
SELECT p.id, t.tamanho,
       CASE WHEN t.tamanho <> 'Único' AND MOD(p.id * 5 + t.ordem * 3, 7) = 0 THEN 0
            WHEN p.outlet = TRUE THEN MOD(p.id * 3 + LENGTH(t.tamanho) * 2 + ASCII(t.tamanho), 5) + 1
            ELSE MOD(p.id * 7 + t.ordem * 5, 24) + 2 END
  FROM produto p
 CROSS JOIN (SELECT 'PP' AS tamanho, 1 AS ordem
             UNION ALL SELECT 'P', 2
             UNION ALL SELECT 'M', 3
             UNION ALL SELECT 'G', 4
             UNION ALL SELECT 'GG', 5
             UNION ALL SELECT 'XG', 6
             UNION ALL SELECT '36', 7
             UNION ALL SELECT '38', 8
             UNION ALL SELECT '40', 9
             UNION ALL SELECT '42', 10
             UNION ALL SELECT '44', 11
             UNION ALL SELECT '46', 12
             UNION ALL SELECT 'Único', 13) t
 WHERE ',' || REPLACE(p.tamanho, ' ', '') || ',' LIKE '%,' || t.tamanho || ',%'
   AND NOT EXISTS (SELECT 1 FROM produto_estoque e WHERE e.produto_id = p.id AND e.tamanho = t.tamanho);

INSERT INTO seed_controle (chave)
SELECT 'estoque-v3' WHERE NOT EXISTS (SELECT 1 FROM seed_controle WHERE chave = 'estoque-v3');

-- =====================================================================
-- GUIA DE TAMANHOS = 4ª posição da galeria (Frente, Verso, Modelo, Guia).
-- Neste projeto a galeria NÃO tem tabela de mídias: são 4 colunas da tabela
-- PRODUTO e a ordem vem de Produto.getGaleria(). Logo, "ordem = 4" é a coluna
-- imagem_guia_tamanhos. Arquivos em static/img (ou uploads/img, que tem prioridade).
-- Escolha por CATEGORIA (enum Categoria):
--   CAMISETA, CAMISA, BLUSA, MOLETOM, JAQUETA -> guia-tamanhos-superior.svg    (tórax / cintura / comprimento / manga)
--   CALCA, BERMUDA                            -> guia-tamanhos-inferior.svg    (cintura / quadril / comprimento / gancho)
--   VESTIDO, SAIA                             -> guia-tamanhos-vestido-saia.svg (busto / cintura / quadril)
-- Só preenche quando o produto ainda não tem guia (o que o admin enviou pelo formulário é mantido).
-- Rodar depois da carga (os produtos precisam existir). Pode rodar várias vezes.
-- =====================================================================
UPDATE produto SET imagem_guia_tamanhos = 'guia-tamanhos-superior.svg'
 WHERE categoria IN ('CAMISETA', 'CAMISA', 'BLUSA', 'MOLETOM', 'JAQUETA')
   AND (imagem_guia_tamanhos IS NULL OR TRIM(imagem_guia_tamanhos) = '');

UPDATE produto SET imagem_guia_tamanhos = 'guia-tamanhos-inferior.svg'
 WHERE categoria IN ('CALCA', 'BERMUDA')
   AND (imagem_guia_tamanhos IS NULL OR TRIM(imagem_guia_tamanhos) = '');

UPDATE produto SET imagem_guia_tamanhos = 'guia-tamanhos-vestido-saia.svg'
 WHERE categoria IN ('VESTIDO', 'SAIA')
   AND (imagem_guia_tamanhos IS NULL OR TRIM(imagem_guia_tamanhos) = '');

-- =====================================================================
-- ENDEREÇOS SALVOS (vários por cliente). Contas que já tinham endereço no perfil ganham esse endereço
-- como o primeiro da lista, já marcado como padrão. Só para quem ainda não tem nenhum endereço salvo,
-- então pode rodar várias vezes. (Ao excluir o último endereço, os campos do perfil também são limpos,
-- então ele não volta sozinho.)
-- =====================================================================
INSERT INTO endereco_usuario (usuario_id, tag, cep, endereco, numero, complemento, bairro, cidade, uf, padrao, criado_em)
SELECT u.id, NULL, u.cep, u.endereco, u.numero, u.complemento, u.bairro, u.cidade, u.uf, TRUE, CURRENT_TIMESTAMP
  FROM usuario u
 WHERE (u.cep IS NOT NULL OR u.endereco IS NOT NULL)
   AND NOT EXISTS (SELECT 1 FROM endereco_usuario e WHERE e.usuario_id = u.id);

-- =====================================================================
-- Fotos reais (PNG com fundo transparente) no lugar dos SVGs. Só troca quando o produto ainda aponta
-- para o SVG antigo; imagem trocada pelo admin continua como está. Idempotente.
-- =====================================================================
UPDATE produto SET imagem_frente = 'bermuda-cargo.png', imagem_costas = 'bermuda-cargo-costas.png' WHERE imagem_frente = 'bermuda-cargo.svg';
UPDATE produto SET imagem_frente = 'bermuda-jeans.png', imagem_costas = 'bermuda-jeans-costas.png' WHERE imagem_frente = 'bermuda-jeans.svg';
UPDATE produto SET imagem_frente = 'blusa-de-moletom-cinza.png', imagem_costas = 'blusa-de-moletom-cinza-costas.png' WHERE imagem_frente = 'blusa-de-moletom-cinza.svg';
UPDATE produto SET imagem_frente = 'calca-alfaiataria-preta.png', imagem_costas = 'calca-alfaiataria-preta-costas.png' WHERE imagem_frente = 'calca-alfaiataria-preta.svg';
UPDATE produto SET imagem_frente = 'calca-jeans-reta.png', imagem_costas = 'calca-jeans-reta-costas.png' WHERE imagem_frente = 'calca-jeans-reta.svg';
UPDATE produto SET imagem_frente = 'calca-jeans-skinny.png', imagem_costas = 'calca-jeans-skinny-costas.png' WHERE imagem_frente = 'calca-jeans-skinny.svg';
UPDATE produto SET imagem_frente = 'calca-jogger.png', imagem_costas = 'calca-jogger-costas.png' WHERE imagem_frente = 'calca-jogger.svg';
UPDATE produto SET imagem_frente = 'camisa-militar.png', imagem_costas = 'camisa-militar-costas.png' WHERE imagem_frente = 'camisa-militar.svg';
UPDATE produto SET imagem_frente = 'camisa-polo-listrada.png', imagem_costas = 'camisa-polo-listrada-costas.png' WHERE imagem_frente = 'camisa-polo-listrada.svg';
UPDATE produto SET imagem_frente = 'camiseta-basica-branca.png', imagem_costas = 'camiseta-basica-branca-costas.png' WHERE imagem_frente = 'camiseta-basica-branca.svg';
UPDATE produto SET imagem_frente = 'camiseta-estampa-floral.png', imagem_costas = 'camiseta-estampa-floral-costas.png' WHERE imagem_frente = 'camiseta-estampa-floral.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-preta.png', imagem_costas = 'camiseta-oversized-preta-costas.png' WHERE imagem_frente = 'camiseta-oversized-preta.svg';
UPDATE produto SET imagem_frente = 'jaqueta-corta-vento.png', imagem_costas = 'jaqueta-corta-vento-costas.png' WHERE imagem_frente = 'jaqueta-corta-vento.svg';
UPDATE produto SET imagem_frente = 'jaqueta-jeans.png', imagem_costas = 'jaqueta-jeans-costas.png' WHERE imagem_frente = 'jaqueta-jeans.svg';
UPDATE produto SET imagem_frente = 'manto-imortal-tricolor-v2.png', imagem_costas = 'manto-imortal-tricolor-costas.png' WHERE imagem_frente IN ('manto-imortal-tricolor.svg', 'manto-imortal-tricolor.png');
UPDATE produto SET imagem_frente = 'moletom-com-capuz-rosa.png', imagem_costas = 'moletom-com-capuz-rosa-costas.png' WHERE imagem_frente = 'moletom-com-capuz-rosa.svg';
UPDATE produto SET imagem_frente = 'regata-fitness.png', imagem_costas = 'regata-fitness-costas.png' WHERE imagem_frente = 'regata-fitness.svg';
UPDATE produto SET imagem_frente = 'saia-midi-floral.png', imagem_costas = 'saia-midi-floral-costas.png' WHERE imagem_frente = 'saia-midi-floral.svg';
UPDATE produto SET imagem_frente = 'short-saia-plissado.png', imagem_costas = 'short-saia-plissado-costas.png' WHERE imagem_frente = 'short-saia-plissado.svg';
UPDATE produto SET imagem_frente = 'vestido-curto-listrado.png', imagem_costas = 'vestido-curto-listrado-costas.png' WHERE imagem_frente = 'vestido-curto-listrado.svg';
UPDATE produto SET imagem_frente = 'vestido-midi-rosa.png', imagem_costas = 'vestido-midi-rosa-costas.png' WHERE imagem_frente = 'vestido-midi-rosa.svg';
UPDATE produto SET imagem_frente = 'camisa-social-branca.png', imagem_costas = 'camisa-social-branca-costas.png' WHERE imagem_frente = 'camisa-social-branca.svg';
UPDATE produto SET imagem_frente = 'camisa-xadrez-flanela.png', imagem_costas = 'camisa-xadrez-flanela-costas.png' WHERE imagem_frente = 'camisa-xadrez-flanela.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-azul-claro.png', imagem_costas = 'camiseta-oversized-azul-claro-costas.png' WHERE imagem_frente = 'camiseta-oversized-azul-claro.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-azul-marinho.png', imagem_costas = 'camiseta-oversized-azul-marinho-costas.png' WHERE imagem_frente = 'camiseta-oversized-azul-marinho.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-bege-bolso.png', imagem_costas = 'camiseta-oversized-bege-bolso-costas.png' WHERE imagem_frente = 'camiseta-oversized-bege-bolso.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-branca.png', imagem_costas = 'camiseta-oversized-branca-costas.png' WHERE imagem_frente = 'camiseta-oversized-branca.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-cinza-mescla.png', imagem_costas = 'camiseta-oversized-cinza-mescla-costas.png' WHERE imagem_frente = 'camiseta-oversized-cinza-mescla.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-listrada.png', imagem_costas = 'camiseta-oversized-listrada-costas.png' WHERE imagem_frente = 'camiseta-oversized-listrada.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-off-white.png', imagem_costas = 'camiseta-oversized-off-white-costas.png' WHERE imagem_frente = 'camiseta-oversized-off-white.svg';
UPDATE produto SET imagem_frente = 'cardigan-de-trico.png', imagem_costas = 'cardigan-de-trico-costas.png' WHERE imagem_frente = 'cardigan-de-trico.svg';
UPDATE produto SET imagem_frente = 'cropped-canelado.png', imagem_costas = 'cropped-canelado-costas.png' WHERE imagem_frente = 'cropped-canelado.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-rosa-bebe.png', imagem_costas = 'camiseta-oversized-rosa-bebe-costas.png' WHERE imagem_frente = 'camiseta-oversized-rosa-bebe.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-verde-militar.png', imagem_costas = 'camiseta-oversized-verde-militar-costas.png' WHERE imagem_frente = 'camiseta-oversized-verde-militar.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-vinho.png', imagem_costas = 'camiseta-oversized-vinho-costas.png' WHERE imagem_frente = 'camiseta-oversized-vinho.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-street-preta.png', imagem_costas = 'camiseta-oversized-street-preta-costas.png' WHERE imagem_frente = 'camiseta-oversized-street-preta.svg';
UPDATE produto SET imagem_frente = 'moletom-oversized-capuz-cinza.png', imagem_costas = 'moletom-oversized-capuz-cinza-costas.png' WHERE imagem_frente = 'moletom-oversized-capuz-cinza.svg';
UPDATE produto SET imagem_frente = 'moletom-oversized-urban-culture-off-white.png', imagem_costas = 'moletom-oversized-urban-culture-off-white-costas.png' WHERE imagem_frente = 'moletom-oversized-urban-culture-off-white.svg';
UPDATE produto SET imagem_frente = 'moletom-oversized-urban-culture-preto.png', imagem_costas = 'moletom-oversized-urban-culture-preto-costas.png' WHERE imagem_frente = 'moletom-oversized-urban-culture-preto.svg';
UPDATE produto SET imagem_frente = 'moletom-oversized-verde-oliva.png', imagem_costas = 'moletom-oversized-verde-oliva-costas.png' WHERE imagem_frente = 'moletom-oversized-verde-oliva.svg';
UPDATE produto SET imagem_frente = 'manto-imortal-tricolor-ii.png', imagem_costas = 'manto-imortal-tricolor-ii-costas.png' WHERE imagem_frente = 'manto-imortal-tricolor-ii.svg';
UPDATE produto SET imagem_frente = 'manto-imortal-tricolor-iii.png', imagem_costas = 'manto-imortal-tricolor-iii-costas.png' WHERE imagem_frente = 'manto-imortal-tricolor-iii.svg';
UPDATE produto SET imagem_frente = 'regata-treino-tricolor.png', imagem_costas = 'regata-treino-tricolor-costas.png' WHERE imagem_frente = 'regata-treino-tricolor.svg';
UPDATE produto SET imagem_frente = 'calca-esportiva-tricolor-preta.png', imagem_costas = 'calca-esportiva-tricolor-preta-costas.png' WHERE imagem_frente = 'calca-esportiva-tricolor-preta.svg';
UPDATE produto SET imagem_frente = 'calca-esportiva-tricolor-azul.png', imagem_costas = 'calca-esportiva-tricolor-azul-costas.png' WHERE imagem_frente = 'calca-esportiva-tricolor-azul.svg';
UPDATE produto SET imagem_frente = 'calca-esportiva-tricolor-branca.png', imagem_costas = 'calca-esportiva-tricolor-branca-costas.png' WHERE imagem_frente = 'calca-esportiva-tricolor-branca.svg';
UPDATE produto SET imagem_frente = 'bermuda-jogador-tricolor-branca.png', imagem_costas = 'bermuda-jogador-tricolor-branca-costas.png' WHERE imagem_frente = 'bermuda-jogador-tricolor-branca.svg';
UPDATE produto SET imagem_frente = 'bermuda-jogador-tricolor-preta.png', imagem_costas = 'bermuda-jogador-tricolor-preta-costas.png' WHERE imagem_frente = 'bermuda-jogador-tricolor-preta.svg';
UPDATE produto SET imagem_frente = 'bermuda-jogador-tricolor-azul.png', imagem_costas = 'bermuda-jogador-tricolor-azul-costas.png' WHERE imagem_frente = 'bermuda-jogador-tricolor-azul.svg';
UPDATE produto SET imagem_frente = 'bone-aba-curva-tricolor-azul.png', imagem_costas = 'bone-aba-curva-tricolor-azul-costas.png' WHERE imagem_frente = 'bone-aba-curva-tricolor-azul.svg';
UPDATE produto SET imagem_frente = 'bone-aba-reta-tricolor-preto.png', imagem_costas = 'bone-aba-reta-tricolor-preto-costas.png' WHERE imagem_frente = 'bone-aba-reta-tricolor-preto.svg';
UPDATE produto SET imagem_frente = 'bone-trucker-tricolor-branco.png', imagem_costas = 'bone-trucker-tricolor-branco-costas.png' WHERE imagem_frente = 'bone-trucker-tricolor-branco.svg';
UPDATE produto SET imagem_frente = 'corta-vento-tricolor-preto.png', imagem_costas = 'corta-vento-tricolor-preto-costas.png' WHERE imagem_frente = 'corta-vento-tricolor-preto.svg';
UPDATE produto SET imagem_frente = 'corta-vento-tricolor-azul.png', imagem_costas = 'corta-vento-tricolor-azul-costas.png' WHERE imagem_frente = 'corta-vento-tricolor-azul.svg';
UPDATE produto SET imagem_frente = 'corta-vento-tricolor-branco.png', imagem_costas = 'corta-vento-tricolor-branco-costas.png' WHERE imagem_frente = 'corta-vento-tricolor-branco.svg';
UPDATE produto SET imagem_frente = 'camiseta-oversized-urban-culture-preta-v2.png', imagem_costas = 'camiseta-oversized-urban-culture-preta-v2-costas.png' WHERE imagem_frente IN ('camiseta-oversized-urban-culture-preta.svg', 'camiseta-oversized-urban-culture-preta.png');
UPDATE produto SET imagem_frente = 'camiseta-oversized-urban-culture-off-white-v2.png', imagem_costas = 'camiseta-oversized-urban-culture-off-white-v2-costas.png' WHERE imagem_frente IN ('camiseta-oversized-urban-culture-off-white.svg', 'camiseta-oversized-urban-culture-off-white.png');
UPDATE produto SET imagem_frente = 'camiseta-oversized-urban-culture-chumbo-v2.png', imagem_costas = 'camiseta-oversized-urban-culture-chumbo-v2-costas.png' WHERE imagem_frente IN ('camiseta-oversized-urban-culture-chumbo.svg', 'camiseta-oversized-urban-culture-chumbo.png');
UPDATE produto SET imagem_frente = 'camiseta-oversized-urban-culture-azul-marinho-v2.png', imagem_costas = 'camiseta-oversized-urban-culture-azul-marinho-v2-costas.png' WHERE imagem_frente IN ('camiseta-oversized-urban-culture-azul-marinho.svg', 'camiseta-oversized-urban-culture-azul-marinho.png');
-- Recorte refeito (sem restos do fundo cinza) nas 4 peças do zip da Nazo Urban Culture.
UPDATE produto SET imagem_frente = 'bone-aba-reta-urban-culture-preto-v2.png', imagem_costas = 'bone-aba-reta-urban-culture-preto-v2-costas.png' WHERE imagem_frente = 'bone-aba-reta-urban-culture-preto.png';
UPDATE produto SET imagem_frente = 'moletom-streets-are-our-park-mescla-v2.png', imagem_costas = 'moletom-streets-are-our-park-mescla-v2-costas.png' WHERE imagem_frente = 'moletom-streets-are-our-park-mescla.png';
UPDATE produto SET imagem_frente = 'camiseta-oversized-skate-create-repeat-off-white-v2.png', imagem_costas = 'camiseta-oversized-skate-create-repeat-off-white-v2-costas.png' WHERE imagem_frente = 'camiseta-oversized-skate-create-repeat-off-white.png';
UPDATE produto SET imagem_frente = 'corta-vento-anorak-urban-culture-preto-v2.png', imagem_costas = 'corta-vento-anorak-urban-culture-preto-v2-costas.png' WHERE imagem_frente = 'corta-vento-anorak-urban-culture-preto.png';
UPDATE produto SET imagem_frente = 'jaqueta-corta-vento-vermelha.png', imagem_costas = 'jaqueta-corta-vento-vermelha-costas.png' WHERE imagem_frente = 'jaqueta-corta-vento-vermelha.svg';
UPDATE produto SET imagem_frente = 'jaqueta-corta-vento-azul-royal.png', imagem_costas = 'jaqueta-corta-vento-azul-royal-costas.png' WHERE imagem_frente = 'jaqueta-corta-vento-azul-royal.svg';
UPDATE produto SET imagem_frente = 'moletom-com-capuz-lilas.png', imagem_costas = 'moletom-com-capuz-lilas-costas.png' WHERE imagem_frente = 'moletom-com-capuz-lilas.svg';
UPDATE produto SET imagem_frente = 'blusa-de-moletom-bordo.png', imagem_costas = 'blusa-de-moletom-bordo-costas.png' WHERE imagem_frente = 'blusa-de-moletom-bordo.svg';
UPDATE produto SET imagem_frente = 'camiseta-basica-preta.png', imagem_costas = 'camiseta-basica-preta-costas.png' WHERE imagem_frente = 'camiseta-basica-preta.svg';
UPDATE produto SET imagem_frente = 'jaqueta-jeans-preta.png', imagem_costas = 'jaqueta-jeans-preta-costas.png' WHERE imagem_frente = 'jaqueta-jeans-preta.svg';
UPDATE produto SET imagem_frente = 'bermuda-jeans-preta.png', imagem_costas = 'bermuda-jeans-preta-costas.png' WHERE imagem_frente = 'bermuda-jeans-preta.svg';
UPDATE produto SET imagem_frente = 'bermuda-jeans-neon.png', imagem_costas = 'bermuda-jeans-neon-costas.png' WHERE imagem_frente = 'bermuda-jeans-neon.svg';
UPDATE produto SET imagem_frente = 'bermuda-cargo-verde.png', imagem_costas = 'bermuda-cargo-verde-costas.png' WHERE imagem_frente = 'bermuda-cargo-verde.svg';
UPDATE produto SET imagem_frente = 'short-saia-plissado-azul-marinho.png', imagem_costas = 'short-saia-plissado-azul-marinho-costas.png' WHERE imagem_frente = 'short-saia-plissado-azul-marinho.svg';
UPDATE produto SET imagem_frente = 'cropped-canelado-preto.png', imagem_costas = 'cropped-canelado-preto-costas.png' WHERE imagem_frente = 'cropped-canelado-preto.svg';
UPDATE produto SET imagem_frente = 'cropped-canelado-turquesa.png', imagem_costas = 'cropped-canelado-turquesa-costas.png' WHERE imagem_frente = 'cropped-canelado-turquesa.svg';
UPDATE produto SET imagem_frente = 'cardigan-de-trico-verde.png', imagem_costas = 'cardigan-de-trico-verde-costas.png' WHERE imagem_frente = 'cardigan-de-trico-verde.svg';
UPDATE produto SET imagem_frente = 'vestido-midi-azul.png', imagem_costas = 'vestido-midi-azul-costas.png' WHERE imagem_frente = 'vestido-midi-azul.svg';
UPDATE produto SET imagem_frente = 'vestido-midi-coral-beach.png', imagem_costas = 'vestido-midi-coral-beach-costas.png' WHERE imagem_frente = 'vestido-midi-coral-beach.svg';
UPDATE produto SET imagem_frente = 'camisa-militar-preta.png', imagem_costas = 'camisa-militar-preta-costas.png' WHERE imagem_frente = 'camisa-militar-preta.svg';
UPDATE produto SET imagem_frente = 'camisa-social-azul-claro.png', imagem_costas = 'camisa-social-azul-claro-costas.png' WHERE imagem_frente = 'camisa-social-azul-claro.svg';
UPDATE produto SET imagem_frente = 'calca-jogger-verde-oliva.png', imagem_costas = 'calca-jogger-verde-oliva-costas.png' WHERE imagem_frente = 'calca-jogger-verde-oliva.svg';
UPDATE produto SET imagem_frente = 'calca-jogger-sunset.png', imagem_costas = 'calca-jogger-sunset-costas.png' WHERE imagem_frente = 'calca-jogger-sunset.svg';
UPDATE produto SET imagem_frente = 'jaqueta-corta-vento-sunset.png', imagem_costas = 'jaqueta-corta-vento-sunset-costas.png' WHERE imagem_frente = 'jaqueta-corta-vento-sunset.svg';
UPDATE produto SET imagem_frente = 'moletom-oversized-capuz-off-white.png', imagem_costas = 'moletom-oversized-capuz-off-white-costas.png' WHERE imagem_frente = 'moletom-oversized-capuz-off-white.svg';
UPDATE produto SET imagem_frente = 'moletom-oversized-preto.png', imagem_costas = 'moletom-oversized-preto-costas.png' WHERE imagem_frente = 'moletom-oversized-preto.svg';
UPDATE produto SET imagem_frente = 'moletom-neon-nights.png', imagem_costas = 'moletom-neon-nights-costas.png' WHERE imagem_frente = 'moletom-neon-nights.svg';
UPDATE produto SET imagem_frente = 'jaqueta-bomber-flamingo.png', imagem_costas = 'jaqueta-bomber-flamingo-costas.png' WHERE imagem_frente = 'jaqueta-bomber-flamingo.svg';
UPDATE produto SET imagem_frente = 'camisa-havaiana-hibisco.png', imagem_costas = 'camisa-havaiana-hibisco-costas.png' WHERE imagem_frente = 'camisa-havaiana-hibisco.svg';
UPDATE produto SET imagem_frente = 'camiseta-retro-86.png', imagem_costas = 'camiseta-retro-86-costas.png' WHERE imagem_frente = 'camiseta-retro-86.svg';
UPDATE produto SET imagem_frente = 'bermuda-tropical-neon.png', imagem_costas = 'bermuda-tropical-neon-costas.png' WHERE imagem_frente = 'bermuda-tropical-neon.svg';
UPDATE produto SET imagem_frente = 'camiseta-neon-sunset.png', imagem_costas = 'camiseta-neon-sunset-costas.png' WHERE imagem_frente = 'camiseta-neon-sunset.svg';
UPDATE produto SET imagem_frente = 'regata-fitness-ciano.png', imagem_costas = 'regata-fitness-ciano-costas.png' WHERE imagem_frente = 'regata-fitness-ciano.svg';
UPDATE produto SET imagem_frente = 'saia-midi-hibisco-noite.png', imagem_costas = 'saia-midi-hibisco-noite-costas.png' WHERE imagem_frente = 'saia-midi-hibisco-noite.svg';
UPDATE produto SET imagem_frente = 'vestido-curto-sunset-stripes.png', imagem_costas = 'vestido-curto-sunset-stripes-costas.png' WHERE imagem_frente = 'vestido-curto-sunset-stripes.svg';
UPDATE produto SET imagem_frente = 'camiseta-palmeiras-miami.png', imagem_costas = 'camiseta-palmeiras-miami-costas.png' WHERE imagem_frente = 'camiseta-palmeiras-miami.svg';
UPDATE produto SET imagem_frente = 'regata-ocean-drive.png', imagem_costas = 'regata-ocean-drive-costas.png' WHERE imagem_frente = 'regata-ocean-drive.svg';

-- Tricolor: regata, calças e bermudas com o escudo bordado (fotos novas com sufixo -v2; troca só quem ainda usa a foto antiga)
UPDATE produto SET imagem_frente = 'regata-treino-tricolor-v2.png', imagem_costas = 'regata-treino-tricolor-v2-costas.png' WHERE imagem_frente = 'regata-treino-tricolor.png';
UPDATE produto SET imagem_frente = 'calca-esportiva-tricolor-preta-v2.png', imagem_costas = 'calca-esportiva-tricolor-preta-v2-costas.png' WHERE imagem_frente = 'calca-esportiva-tricolor-preta.png';
UPDATE produto SET imagem_frente = 'calca-esportiva-tricolor-azul-v2.png', imagem_costas = 'calca-esportiva-tricolor-azul-v2-costas.png' WHERE imagem_frente = 'calca-esportiva-tricolor-azul.png';
UPDATE produto SET imagem_costas = 'calca-esportiva-tricolor-branca-v2-costas.png' WHERE imagem_costas = 'calca-esportiva-tricolor-branca-costas.png';
UPDATE produto SET imagem_frente = 'bermuda-jogador-tricolor-branca-v2.png', imagem_costas = 'bermuda-jogador-tricolor-branca-v2-costas.png' WHERE imagem_frente = 'bermuda-jogador-tricolor-branca.png';
UPDATE produto SET imagem_frente = 'bermuda-jogador-tricolor-preta-v2.png', imagem_costas = 'bermuda-jogador-tricolor-preta-v2-costas.png' WHERE imagem_frente = 'bermuda-jogador-tricolor-preta.png';
UPDATE produto SET imagem_frente = 'bermuda-jogador-tricolor-azul-v2.png', imagem_costas = 'bermuda-jogador-tricolor-azul-v2-costas.png' WHERE imagem_frente = 'bermuda-jogador-tricolor-azul.png';
