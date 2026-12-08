# Modelo de dados — analizator-project (CSI602 Banco de Dados I, UFOP)

SGBD: **PostgreSQL 14+** · Acesso: **JDBC puro** (`Connection`/`PreparedStatement`/`ResultSet`, sem ORM).

| Arquivo | Conteúdo |
|---|---|
| [01_criacao.sql](01_criacao.sql) | Tabelas, restrições, índices, gatilhos e visões |
| [02_povoamento.sql](02_povoamento.sql) | Carga inicial (catálogo do `etf-composition.json`, cotações/proventos reais, dados fictícios de investidores) |
| [03_consultas.sql](03_consultas.sql) | Consultas de exemplo usadas pela aplicação |

Os scripts não são executados à mão. Na inicialização, a aplicação cria o banco (se ele não existir) e
executa `01_criacao.sql` e `02_povoamento.sql` via JDBC, na classe `InicializadorBanco`.

Para rodar a aplicação apontando para o banco, defina as variáveis de ambiente (os valores padrão estão em `application.yaml`):

| Variável | Padrão |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/analizator` |
| `DB_USER` | `postgres` |
| `DB_PASSWORD` | *(vazio)* |

A interface de cadastro e consulta fica em `http://localhost:8080/banco.html`, também acessível pelo link "Banco de dados" no topo do painel.

### Camada de acesso (sem ORM)

| Peça | Papel |
|---|---|
| `persistence/ConnectionFactory` | Abre conexões com `DriverManager.getConnection` (único uso do driver) |
| `persistence/dao/*Dao` | SQL escrito à mão em `PreparedStatement`; leitura com `ResultSet` |
| `AtivoDao.inserir` | Transação manual (`setAutoCommit(false)` / `commit` / `rollback`): superclasse + subclasse |
| `CotacaoDao.gravarLote` | `addBatch`/`executeBatch` com `INSERT … ON CONFLICT DO UPDATE` numa transação |
| `handler/TradutorErroBanco` | Traduz SQLSTATE e nome da restrição (`uk_`, `fk_`, `ck_`) em resposta HTTP legível |

---

## 1. Diagrama ER (conceitual)

Notação pé-de-galinha. `||` = exatamente um, `o|` = zero ou um, `|{` = um ou mais, `o{` = zero ou mais.

```mermaid
erDiagram
    MERCADO           ||--o{ ETF               : negocia
    MERCADO           ||--o{ ATIVO             : negocia
    MERCADO           ||--o{ INDICE_REFERENCIA : sedia
    GESTORA           ||--o{ ETF               : administra
    INDICE_REFERENCIA |o--o{ ETF               : "é replicado por"
    ETF               ||--o{ COMPOSICAO        : "compõe-se de"
    ATIVO             ||--o{ COMPOSICAO        : "integra"
    SETOR             |o--o{ ATIVO             : classifica
    ATIVO             ||--o| ACAO              : "é um"
    ATIVO             ||--o| TITULO            : "é um"
    ETF               ||--o{ COTACAO           : "possui (identificador)"
    ETF               ||--o{ PROVENTO          : distribui
    INVESTIDOR        ||--o{ CARTEIRA          : possui
    CARTEIRA          ||--o{ TRANSACAO         : registra
    ETF               ||--o{ TRANSACAO         : "é negociado em"

    MERCADO {
        char sigla PK
        string nome
        char moeda
    }
    GESTORA {
        int id_gestora PK
        string nome UK
        string identificador_registro UK
        string pais
        string site
    }
    INDICE_REFERENCIA {
        int id_indice PK
        string nome UK
        string provedor
    }
    ETF {
        int id_etf PK
        string ticker "UK com mercado"
        string nome
        decimal taxa_administracao
        date data_inicio
    }
    SETOR {
        int id_setor PK
        string nome UK
    }
    ATIVO {
        int id_ativo PK
        string ticker "UK com mercado"
        string nome
        string tipo_ativo "ACAO | TITULO | OUTRO"
    }
    ACAO {
        string classe "ON PN UNIT ORD ADR"
        char cnpj_emissor
    }
    TITULO {
        string emissor
        string indexador
        decimal taxa
        date data_vencimento
    }
    COMPOSICAO {
        date data_referencia PK
        decimal peso_percentual
    }
    COTACAO {
        date data "chave parcial"
        decimal abertura
        decimal maxima
        decimal minima
        decimal fechamento
        bigint volume
    }
    PROVENTO {
        int id_provento PK
        string tipo
        date data_com
        date data_pagamento
        decimal valor_por_cota
    }
    INVESTIDOR {
        int id_investidor PK
        string nome
        char cpf UK
        string email UK
        string perfil_risco
        date data_cadastro
    }
    CARTEIRA {
        int id_carteira PK
        string nome
        string descricao
        date data_criacao
    }
    TRANSACAO {
        int id_transacao PK
        char tipo "C ou V"
        date data
        decimal quantidade
        decimal preco_unitario
        decimal taxas
    }
```

> O Mermaid não tem símbolo de especialização nem de entidade fraca. No diagrama
> entregue (ex.: brModelo, notação Chen), desenhe:
> * **ATIVO → {AÇÃO, TÍTULO}** como especialização **parcial (p)** e **disjunta (d)**,
>   com discriminador `tipo_ativo`;
> * **COTAÇÃO** como **entidade fraca** (retângulo duplo), com relacionamento
>   identificador (losango duplo) com ETF e `data` como chave parcial (sublinhado tracejado);
> * **COMPOSIÇÃO** como **relacionamento N:M** entre ETF e ATIVO com os atributos
>   `peso_percentual` e `data_referencia`.

### 1.1 Entidades

| Entidade | Tipo | Identificador | Observação |
|---|---|---|---|
| MERCADO | forte | `sigla` | Remove a DF `mercado → moeda` das demais tabelas (3FN) |
| GESTORA | forte | `id_gestora` | `nome` e `identificador_registro` são chaves candidatas |
| ÍNDICE DE REFERÊNCIA | forte | `id_indice` | |
| ETF | forte | `id_etf` | Chave candidata `(ticker, mercado)` |
| SETOR | forte | `id_setor` | |
| ATIVO | forte, superclasse | `id_ativo` | Chave candidata `(ticker, mercado)` |
| AÇÃO, TÍTULO | subclasses | herdam `id_ativo` | Especialização **parcial e disjunta**. Cripto, commodity e caixa ficam como `OUTRO` |
| COTAÇÃO | **fraca** (dona: ETF) | `(id_etf, data)` | `data` é a chave parcial |
| PROVENTO | forte | `id_provento` | Chave candidata `(id_etf, tipo, data_com)` |
| INVESTIDOR | forte | `id_investidor` | `cpf` e `email` são chaves candidatas |
| CARTEIRA | forte | `id_carteira` | Chave candidata `(id_investidor, nome)` |
| TRANSAÇÃO | forte | `id_transacao` | Uma carteira pode comprar/vender o mesmo ETF várias vezes |

### 1.2 Relacionamentos

| Relacionamento | Cardinalidade | Participação |
|---|---|---|
| GESTORA *administra* ETF | 1 : N | ETF **total**, GESTORA parcial |
| ÍNDICE *é replicado por* ETF | 1 : N | ETF parcial (ARKK é de gestão ativa) |
| MERCADO *negocia* ETF / ATIVO; *sedia* ÍNDICE | 1 : N | total do lado N |
| ETF *compõe-se de* ATIVO (COMPOSIÇÃO) | **N : M** + atributos | parcial nos dois lados |
| SETOR *classifica* ATIVO | 1 : N | ATIVO parcial |
| ATIVO *é um* AÇÃO / TÍTULO | especialização | parcial, disjunta |
| ETF *possui* COTAÇÃO | 1 : N, **identificador** | COTAÇÃO total |
| ETF *distribui* PROVENTO | 1 : N | PROVENTO total |
| INVESTIDOR *possui* CARTEIRA | 1 : N | CARTEIRA total |
| CARTEIRA *registra* TRANSAÇÃO | 1 : N | TRANSAÇÃO total |
| ETF *é negociado em* TRANSAÇÃO | 1 : N | TRANSAÇÃO total |

### 1.3 Atributos derivados (não armazenados)

| Atributo | Como é obtido |
|---|---|
| Variação diária, % de variação | `LAG(fechamento)` sobre COTAÇÃO → visão `vw_ultima_cotacao` |
| Posição atual, preço médio, valor de mercado | Soma de compras − vendas em TRANSAÇÃO → visão `vw_posicao_carteira` |
| Moeda do ETF/ativo | Junção com MERCADO |
| Ranking do ativo no ETF | `ORDER BY peso_percentual DESC` |
| Sentimento e notícias | Calculados em tempo real a partir da API (fora do banco) |

---

## 2. Modelo lógico relacional

Notação: **PK** em negrito, *FK* em itálico com a tabela referenciada.

```
MERCADO           (**sigla**, nome, moeda)
                  UK(nome)

GESTORA           (**id_gestora**, nome, identificador_registro, pais, site)
                  UK(nome); UK(identificador_registro)

INDICE_REFERENCIA (**id_indice**, nome, provedor, *sigla_mercado*)
                  sigla_mercado → MERCADO(sigla)
                  UK(nome)

ETF               (**id_etf**, ticker, nome, taxa_administracao, data_inicio,
                   *sigla_mercado*, *id_gestora*, *id_indice*)
                  sigla_mercado → MERCADO(sigla)
                  id_gestora    → GESTORA(id_gestora)              NOT NULL
                  id_indice     → INDICE_REFERENCIA(id_indice)     NULL, ON DELETE SET NULL
                  UK(ticker, sigla_mercado)

SETOR             (**id_setor**, nome)
                  UK(nome)

ATIVO             (**id_ativo**, ticker, nome, tipo_ativo, *sigla_mercado*, *id_setor*)
                  sigla_mercado → MERCADO(sigla)
                  id_setor      → SETOR(id_setor)                  NULL, ON DELETE SET NULL
                  UK(ticker, sigla_mercado)
                  CHECK tipo_ativo ∈ {ACAO, TITULO, OUTRO}

ACAO              (***id_ativo***, classe, cnpj_emissor)
                  id_ativo → ATIVO(id_ativo)                       ON DELETE CASCADE
                  CHECK classe ∈ {ON, PN, UNIT, ORD, ADR}

TITULO            (***id_ativo***, emissor, indexador, taxa, data_vencimento)
                  id_ativo → ATIVO(id_ativo)                       ON DELETE CASCADE
                  CHECK indexador ∈ {PRE, SELIC, IPCA, CDI, IGPM}

COMPOSICAO        (***id_etf***, ***id_ativo***, **data_referencia**, peso_percentual)
                  id_etf   → ETF(id_etf)                           ON DELETE CASCADE
                  id_ativo → ATIVO(id_ativo)
                  CHECK 0 < peso_percentual ≤ 100

COTACAO           (***id_etf***, **data**, abertura, maxima, minima, fechamento, volume)
                  id_etf → ETF(id_etf)                             ON DELETE CASCADE
                  CHECK minima ≤ abertura, fechamento ≤ maxima

PROVENTO          (**id_provento**, *id_etf*, tipo, data_com, data_pagamento, valor_por_cota)
                  id_etf → ETF(id_etf)                             ON DELETE CASCADE
                  UK(id_etf, tipo, data_com)
                  CHECK tipo ∈ {DIVIDENDO, RENDIMENTO, JCP}; data_pagamento ≥ data_com

INVESTIDOR        (**id_investidor**, nome, cpf, email, perfil_risco, data_cadastro)
                  UK(cpf); UK(email)
                  CHECK perfil_risco ∈ {CONSERVADOR, MODERADO, ARROJADO}

CARTEIRA          (**id_carteira**, *id_investidor*, nome, descricao, data_criacao)
                  id_investidor → INVESTIDOR(id_investidor)        ON DELETE CASCADE
                  UK(id_investidor, nome)

TRANSACAO         (**id_transacao**, *id_carteira*, *id_etf*, tipo, data,
                   quantidade, preco_unitario, taxas)
                  id_carteira → CARTEIRA(id_carteira)              ON DELETE CASCADE
                  id_etf      → ETF(id_etf)
                  CHECK tipo ∈ {C, V}; quantidade > 0; preco_unitario > 0; taxas ≥ 0
```

### 2.1 Regras de mapeamento aplicadas

1. **Entidade forte → tabela.** Chave substituta `INTEGER GENERATED BY DEFAULT AS IDENTITY`; as chaves naturais viram `UNIQUE`.
2. **Entidade fraca (COTAÇÃO) → tabela** cuja PK é a PK da dona + a chave parcial `(id_etf, data)`, com `ON DELETE CASCADE`.
3. **Relacionamento 1:N → FK no lado N.** Quando a participação é total, a FK é `NOT NULL`.
4. **Relacionamento N:M (COMPOSIÇÃO) → tabela própria.** A PK é composta pelas duas FKs + `data_referencia`, o que permite guardar o histórico de composições.
5. **Especialização → uma tabela por subclasse** (ACAO, TITULO), com PK = FK para ATIVO e discriminador `tipo_ativo` na superclasse. Como a especialização é parcial, não há linha de subclasse para `OUTRO`.
6. **Atributos multivalorados/derivados:** não há multivalorados. Os derivados ficam em visões (seção 1.3).

### 2.2 Normalização

Todas as tabelas estão na **3FN**:
- **1FN:** todos os atributos são atômicos. As holdings, que no JSON eram uma lista dentro do ETF, foram para COMPOSIÇÃO.
- **2FN:** em COMPOSIÇÃO e COTAÇÃO (PKs compostas), `peso_percentual` e os preços dependem da chave inteira.
- **3FN:**
  - `moeda` dependia de `mercado`, que não é chave em ETF, e foi para MERCADO;
  - o nome do índice e o nome do setor, que se repetiam no JSON, viraram entidades próprias;
  - `nome` e `setor` do ativo, que o JSON repetia em cada ETF (VALE3 aparece em 4 ETFs), passaram a ser gravados uma única vez em ATIVO.

### 2.3 Restrições implementadas por gatilho (PL/pgSQL)

| Regra | Gatilho | Por que não é CHECK |
|---|---|---|
| Soma dos pesos de um ETF por data ≤ 100 % | `trg_composicao_peso_maximo` | Envolve várias linhas |
| Saldo de cotas nunca negativo ao longo do tempo (inclusive ao excluir uma compra) | `trg_transacao_saldo_nao_negativo` | Envolve várias linhas e a ordem cronológica |
| `tipo_ativo` coerente com a subclasse existente (disjunção) | `trg_especializacao_*` (DEFERRABLE) | Envolve várias tabelas. É verificado no COMMIT, para que ativo e subclasse sejam inseridos na mesma transação JDBC |

**Concorrência.** Os gatilhos de peso e de saldo bloqueiam com `SELECT … FOR UPDATE` a linha do ETF ou da carteira antes de somar. Sem isso, em READ COMMITTED, duas vendas simultâneas que cabem sozinhas no saldo mas não juntas poderiam ser aceitas as duas. Testado: a segunda sessão espera o COMMIT da primeira e então é recusada.

---

## 3. Povoamento — origem dos dados

| Tabela | Linhas | Origem |
|---|---|---|
| mercado | 7 | BR, US e as bolsas dos ativos estrangeiros (HK, JP, CH, FR) + GL (cripto/commodity) |
| gestora | 10 | Gestoras reais dos ETFs do catálogo |
| indice_referencia | 16 | `indexTracked` do JSON + IMA-B e ICE Treasury 20+ |
| etf | 22 | Os 20 do JSON + **IMAB11** e **TLT** (renda fixa, para a subclasse TÍTULO) |
| setor | 17 | Os 16 setores do JSON + "Governo" |
| ativo / acao / titulo | 114 / 93 / 8 | Holdings do JSON. Os títulos de IMAB11/TLT são **ilustrativos** |
| composicao | 192 | JSON (data de referência 2026-07) |
| cotacao | 1 320 | **Reais**, Yahoo Finance: últimos 60 pregões de cada ETF |
| provento | 42 | **Reais**, Yahoo Finance: últimos 12 meses (os ETFs BR do catálogo não distribuíram no período). A API só informa a data-com, então `data_pagamento` fica NULL |
| investidor / carteira / transacao | 5 / 7 / 28 | **Fictícios.** O preço de cada transação é o fechamento real do ETF na data |

As taxas de administração são aproximadas e servem apenas para fins didáticos.
