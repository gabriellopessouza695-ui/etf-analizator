-- =============================================================================
-- analizator-project — CSI602 Banco de Dados I (UFOP)
-- Script 03: consultas de exemplo (as mesmas que a aplicação executará via
-- PreparedStatement; os '?' da aplicação aparecem aqui como valores fixos).
-- =============================================================================

-- Q1. Catálogo de ETFs de um mercado, com gestora, índice e última cotação.
SELECT e.ticker, e.nome, g.nome AS gestora,
       COALESCE(i.nome, 'Gestão ativa') AS indice,
       e.taxa_administracao, m.moeda,
       u.data AS data_cotacao, u.fechamento, u.variacao_percentual
  FROM etf e
  JOIN mercado m                ON m.sigla = e.sigla_mercado
  JOIN gestora g                ON g.id_gestora = e.id_gestora
  LEFT JOIN indice_referencia i ON i.id_indice = e.id_indice
  LEFT JOIN vw_ultima_cotacao u ON u.id_etf = e.id_etf
 WHERE e.sigla_mercado = 'BR'
 ORDER BY e.ticker;

-- Q2. Composição mais recente de um ETF, com setor e detalhes da subclasse.
SELECT a.ticker, a.nome, a.tipo_ativo, s.nome AS setor, c.peso_percentual,
       ac.classe, t.indexador, t.data_vencimento
  FROM composicao c
  JOIN etf e         ON e.id_etf = c.id_etf
  JOIN ativo a       ON a.id_ativo = c.id_ativo
  LEFT JOIN setor s  ON s.id_setor = a.id_setor
  LEFT JOIN acao ac  ON ac.id_ativo = a.id_ativo
  LEFT JOIN titulo t ON t.id_ativo = a.id_ativo
 WHERE e.ticker = 'BOVA11' AND e.sigla_mercado = 'BR'
   AND c.data_referencia = (SELECT MAX(data_referencia) FROM composicao WHERE id_etf = e.id_etf)
 ORDER BY c.peso_percentual DESC;

-- Q3. Posição consolidada de uma carteira (visão) e resultado não realizado.
SELECT p.ticker, p.sigla_mercado, p.quantidade, p.preco_medio_compra,
       p.ultima_cotacao, p.valor_mercado,
       ROUND((p.ultima_cotacao / p.preco_medio_compra - 1) * 100, 2) AS resultado_percentual
  FROM vw_posicao_carteira p
  JOIN carteira c   ON c.id_carteira = p.id_carteira
  JOIN investidor i ON i.id_investidor = c.id_investidor
 WHERE i.cpf = '52998224725' AND c.nome = 'Aposentadoria'
 ORDER BY p.valor_mercado DESC;

-- Q4. Exposição setorial "look-through" de uma carteira:
--     carteira → posição em ETF → composição → ativo → setor.
--     Exposição = valor da posição × peso do ativo no ETF.
SELECT COALESCE(s.nome, 'Não classificado') AS setor,
       ROUND(SUM(p.valor_mercado * c.peso_percentual / 100), 2)               AS exposicao,
       ROUND(100 * SUM(p.valor_mercado * c.peso_percentual / 100)
             / SUM(SUM(p.valor_mercado * c.peso_percentual / 100)) OVER (), 2) AS percentual
  FROM vw_posicao_carteira p
  JOIN composicao c ON c.id_etf = p.id_etf
                   AND c.data_referencia = (SELECT MAX(data_referencia)
                                              FROM composicao WHERE id_etf = p.id_etf)
  JOIN ativo a      ON a.id_ativo = c.id_ativo
  LEFT JOIN setor s ON s.id_setor = a.id_setor
 WHERE p.id_carteira = (SELECT c2.id_carteira
                          FROM carteira c2 JOIN investidor i ON i.id_investidor = c2.id_investidor
                         WHERE i.cpf = '74682489070' AND c2.nome = 'Diversificada')
 GROUP BY s.nome
 ORDER BY exposicao DESC;

-- Q5. Sobreposição entre pares de ETFs: ativos em comum e soma do menor peso.
SELECT e1.ticker AS etf_1, e2.ticker AS etf_2,
       COUNT(*) AS ativos_em_comum,
       SUM(LEAST(c1.peso_percentual, c2.peso_percentual)) AS sobreposicao_percentual
  FROM composicao c1
  JOIN composicao c2 ON c2.id_ativo = c1.id_ativo
                    AND c2.data_referencia = c1.data_referencia
                    AND c2.id_etf > c1.id_etf
  JOIN etf e1 ON e1.id_etf = c1.id_etf
  JOIN etf e2 ON e2.id_etf = c2.id_etf
 GROUP BY e1.ticker, e2.ticker
HAVING COUNT(*) >= 3
 ORDER BY sobreposicao_percentual DESC;

-- Q6. Proventos recebidos por carteira nos últimos 12 meses
--     (cotas em custódia na data-com × valor por cota).
SELECT i.nome AS investidor, c.nome AS carteira, e.ticker, p.data_com, p.valor_por_cota,
       saldo.quantidade,
       ROUND(saldo.quantidade * p.valor_por_cota, 2) AS valor_recebido
  FROM provento p
  JOIN etf e ON e.id_etf = p.id_etf
  CROSS JOIN carteira c
  JOIN investidor i ON i.id_investidor = c.id_investidor
  CROSS JOIN LATERAL (
        SELECT SUM(CASE t.tipo WHEN 'C' THEN t.quantidade ELSE -t.quantidade END) AS quantidade
          FROM transacao t
         WHERE t.id_carteira = c.id_carteira AND t.id_etf = p.id_etf
           AND t.data < p.data_com) saldo
 WHERE p.data_com >= CURRENT_DATE - INTERVAL '12 months'
   AND saldo.quantidade > 0
 ORDER BY i.nome, c.nome, p.data_com;

-- Q7. Patrimônio por investidor, separado por moeda.
SELECT i.nome, m.moeda, COUNT(DISTINCT c.id_carteira) AS carteiras,
       SUM(p.valor_mercado) AS patrimonio
  FROM investidor i
  JOIN carteira c                ON c.id_investidor = i.id_investidor
  JOIN vw_posicao_carteira p     ON p.id_carteira = c.id_carteira
  JOIN mercado m                 ON m.sigla = p.sigla_mercado
 GROUP BY i.nome, m.moeda
 ORDER BY i.nome, m.moeda;

-- Q8. Gestoras: quantidade de ETFs, taxa média e índices replicados.
SELECT g.nome, COUNT(e.id_etf) AS qtd_etfs,
       ROUND(AVG(e.taxa_administracao), 3) AS taxa_media,
       STRING_AGG(DISTINCT COALESCE(i.nome, 'Gestão ativa'), ', ') AS indices
  FROM gestora g
  LEFT JOIN etf e               ON e.id_gestora = g.id_gestora
  LEFT JOIN indice_referencia i ON i.id_indice = e.id_indice
 GROUP BY g.nome
 ORDER BY qtd_etfs DESC, g.nome;

-- Q9. Títulos de renda fixa presentes em ETFs, por prazo até o vencimento.
SELECT e.ticker AS etf, a.ticker AS titulo, t.emissor, t.indexador, t.taxa,
       t.data_vencimento,
       ROUND((t.data_vencimento - CURRENT_DATE) / 365.25, 1) AS anos_ate_vencimento,
       c.peso_percentual
  FROM titulo t
  JOIN ativo a      ON a.id_ativo = t.id_ativo
  JOIN composicao c ON c.id_ativo = a.id_ativo
  JOIN etf e        ON e.id_etf = c.id_etf
 ORDER BY e.ticker, t.data_vencimento;
