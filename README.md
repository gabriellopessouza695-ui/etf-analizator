# D.I.G.S — ETF Analizator

Trabalho prático de **CSI602 – Banco de Dados I** (UFOP).

| | |
|---|---|
| **SBD** | **PostgreSQL** (testado nas versões 16 e 18) |
| **Acesso ao banco** | JDBC puro (`Connection` / `PreparedStatement` / `ResultSet`), **sem ORM** e sem JdbcTemplate: todo SQL é escrito à mão |
| **Aplicação** | Java 17 · Spring Boot 4 (somente a camada web) · HTML/CSS/JavaScript |

## Integrantes

| Nome | Matrícula |
|---|---|
|  |  |
|  |  |
|  |  |

---

## 1. Descrição do sistema

O ETF Analizator é uma aplicação web para acompanhar **ETFs** (fundos de índice) do Brasil (B3) e dos
Estados Unidos (NYSE/Nasdaq). Ela tem duas partes:

- **Painel de mercado** (`/`): cotação em tempo real, gráfico, notícias, sentimento e sugestões de
  diversificação. A lista de ETFs e a composição de cada fundo vêm do banco; os preços em tempo real vêm
  de APIs gratuitas (Yahoo Finance).
- **Banco de dados** (`/banco.html`): cadastro e consulta de todas as entidades:
  - **Catálogo:** gestoras, índices de referência, setores.
  - **ETFs:** composição (ETF × ativos, com peso e data), cotações diárias (lançamento manual ou importação
    do Yahoo) e proventos.
  - **Ativos:** com especialização em **Ação** e **Título de renda fixa**.
  - **Investidores, carteiras e transações** de compra e venda, com posição consolidada e exposição
    setorial "look-through" (carteira → ETF → composição → setor).
  - **Relatórios:** patrimônio por investidor, resumo por gestora, sobreposição entre ETFs e proventos
    recebidos.

Os entregáveis de banco ficam na pasta [`database/`](database/):

| Arquivo | Conteúdo |
|---|---|
| [`MODELO.md`](database/MODELO.md) | Diagrama ER, entidades, relacionamentos, modelo lógico e normalização |
| [`01_criacao.sql`](database/01_criacao.sql) | Criação das 14 tabelas, restrições, índices, gatilhos e visões |
| [`02_povoamento.sql`](database/02_povoamento.sql) | Povoamento inicial |
| [`03_consultas.sql`](database/03_consultas.sql) | Consultas de exemplo usadas pela aplicação |

---

## 2. Requisitos e regras de negócio

### Requisitos funcionais

- **RF01.** Cadastrar e listar gestoras, índices de referência e setores.
- **RF02.** Cadastrar, listar e excluir ETFs, informando mercado, gestora, índice (opcional: gestão ativa)
  e taxa de administração.
- **RF03.** Cadastrar ativos como Ação (classe e CNPJ do emissor), Título (emissor, indexador, taxa e
  vencimento) ou Outro (cripto, commodity, caixa).
- **RF04.** Manter a composição de cada ETF, ou seja, os ativos com peso percentual e data de referência.
- **RF05.** Registrar cotações diárias de um ETF manualmente ou importá-las do Yahoo Finance.
- **RF06.** Registrar proventos (dividendo, rendimento, JCP) com data-com, data de pagamento e valor por cota.
- **RF07.** Cadastrar investidores e suas carteiras.
- **RF08.** Registrar compras e vendas de cotas de ETFs em uma carteira.
- **RF09.** Consultar a posição da carteira (quantidade, preço médio, valor de mercado, resultado) e sua
  exposição setorial.
- **RF10.** Emitir relatórios: patrimônio por investidor e moeda, resumo por gestora, sobreposição
  entre ETFs e proventos recebidos.

### Regras de negócio (garantidas pelo próprio banco)

| # | Regra | Implementação |
|---|---|---|
| RN01 | Um ticker de ETF ou de ativo é único dentro de cada mercado | `UNIQUE (ticker, sigla_mercado)` |
| RN02 | CPF e e-mail do investidor são únicos; o CPF tem 11 dígitos | `UNIQUE` + `CHECK` |
| RN03 | Um investidor não pode ter duas carteiras com o mesmo nome | `UNIQUE (id_investidor, nome)` |
| RN04 | O peso de um ativo num ETF fica entre 0 e 100 %, **e a soma dos pesos** de um ETF numa data não passa de 100 % | `CHECK` + gatilho `trg_composicao_peso_maximo` |
| RN05 | Não se vende mais cotas do que se possui, nem antes de ter comprado; também não se exclui uma compra que sustenta vendas posteriores | gatilho `trg_transacao_saldo_nao_negativo` (com bloqueio `FOR UPDATE` contra concorrência) |
| RN06 | Um ativo é **ou** Ação **ou** Título **ou** Outro (especialização disjunta e coerente com o tipo) | gatilho `DEFERRABLE` verificado no `COMMIT` |
| RN07 | Numa cotação, abertura e fechamento ficam entre a mínima e a máxima, e os preços são positivos | `CHECK` |
| RN08 | A data de pagamento de um provento não é anterior à data-com | `CHECK` |
| RN09 | Uma transação tem tipo C (compra) ou V (venda), quantidade e preço positivos e taxas não negativas | `CHECK` |
| RN10 | Uma gestora com ETFs, um ativo presente numa composição e um ETF já negociado não podem ser excluídos | chaves estrangeiras (`RESTRICT`) |
| RN11 | Excluir um investidor exclui suas carteiras e transações; excluir um ETF exclui suas cotações, proventos e composição | `ON DELETE CASCADE` |

Quando uma regra é violada, a interface mostra uma mensagem em português, por exemplo *"Saldo
insuficiente: a carteira 1 ficaria com -5 cotas do ETF 3"* ou *"Já existe um investidor com esse CPF"*.

---

## 3. Como executar

### 3.1 Pré-requisitos

- **Java 17** ou superior (`java -version`). O Maven não precisa ser instalado: o projeto traz o
  *wrapper* `mvnw`.
- **PostgreSQL 14** ou superior.

### 3.2 Instalar o PostgreSQL

**Windows**

1. Baixe o instalador em <https://www.postgresql.org/download/windows/> ou rode
   `winget install PostgreSQL.PostgreSQL.18`.
2. Durante a instalação:
   - **Password:** crie a senha do superusuário `postgres` e **anote-a**. Ela será o `DB_PASSWORD`.
   - **Port:** mantenha `5432`.
   - **Locale:** pode manter o padrão.
   - **Stack Builder:** pode cancelar ao final, não é necessário.
3. O PostgreSQL fica instalado como serviço do Windows (`postgresql-x64-18`) e inicia sozinho.

**Linux (Debian/Ubuntu)**

```bash
sudo apt install postgresql
sudo -u postgres psql -c "ALTER USER postgres PASSWORD 'sua_senha';"
```

### 3.3 Criar o banco vazio `analizator`

Basta criar o banco **vazio**. Na primeira execução a aplicação cria as tabelas e insere os dados sozinha
(seção 3.5). Escolha uma das opções:

- **pgAdmin 4**, instalado junto com o PostgreSQL no Windows: *Servers → PostgreSQL → Databases* →
  botão direito → *Create → Database…* → nome `analizator` → *Save*.
- **Terminal (Windows / PowerShell):**
  ```powershell
  & "C:\Program Files\PostgreSQL\18\bin\createdb.exe" -U postgres analizator
  ```
- **Terminal (Linux):**
  ```bash
  createdb -U postgres -h localhost analizator
  ```

### 3.4 Configurar a conexão (`DB_PASSWORD`)

A aplicação lê a conexão de variáveis de ambiente. Só a senha é obrigatória; o resto já tem valor padrão
em [`application.yaml`](src/main/resources/application.yaml):

| Variável | Padrão | Significado |
|---|---|---|
| `DB_PASSWORD` | *(vazio)* | Senha do usuário `postgres`, a definida na instalação |
| `DB_USER` | `postgres` | Usuário do banco |
| `DB_URL` | `jdbc:postgresql://localhost:5432/analizator` | Servidor, porta e nome do banco |
| `DB_INIT` | `true` | Cria e povoa o esquema automaticamente se ele não existir |

### 3.5 Rodar a aplicação

Na pasta do projeto:

**Windows (PowerShell)**
```powershell
$env:DB_PASSWORD = "sua_senha"
.\mvnw.cmd spring-boot:run
```

**Linux / macOS**
```bash
DB_PASSWORD=sua_senha ./mvnw spring-boot:run
```

Na **primeira execução**, se a tabela `etf` não existir, a aplicação executa
`database/01_criacao.sql` e `database/02_povoamento.sql` via JDBC (`Statement`). No log aparece:

```
Tabela 'etf' não encontrada em jdbc:postgresql://localhost:5432/analizator — criando e povoando o esquema…
Script database/01_criacao.sql executado em … ms
Script database/02_povoamento.sql executado em … ms
Esquema criado e povoado com sucesso
```

Nas execuções seguintes o esquema é detectado e nenhum script é executado, então os dados cadastrados
são preservados.

Depois de iniciar, abra no navegador:

| Endereço | O que é |
|---|---|
| <http://localhost:8080/banco.html> | Cadastro e consulta do banco de dados |
| <http://localhost:8080/> | Painel de mercado |
| <http://localhost:8080/swagger-ui.html> | Documentação da API REST |

### 3.6 Voltar o banco ao estado inicial

Para descartar o que foi cadastrado e recomeçar, apague e recrie o banco vazio, por exemplo pelo pgAdmin
(*Delete* e depois *Create → Database*). Em seguida, inicie a aplicação de novo: ela recria tudo. Também
é possível executar os dois scripts manualmente com `psql`:

```powershell
$env:PGCLIENTENCODING = "UTF8"
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d analizator -f database/01_criacao.sql
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d analizator -f database/02_povoamento.sql
```

### 3.7 Problemas comuns

| Sintoma | Causa provável |
|---|---|
| `autenticação do tipo senha falhou` no log | `DB_PASSWORD` ausente ou incorreta |
| `o banco de dados "analizator" não existe` | O banco vazio não foi criado (seção 3.3) |
| `Connection refused` | O serviço do PostgreSQL está parado ou não está na porta 5432 |
| A página do banco mostra "Banco de dados indisponível" | Qualquer um dos itens acima. Corrija e reinicie a aplicação |
| `Port 8080 was already in use` | Já existe outra instância rodando. Feche-a ou use `--server.port=8081` |

---

## 4. Organização do código

```
database/                       Entregáveis: modelo, scripts de criação, povoamento e consultas
src/main/java/.../persistence/
  ConnectionFactory.java        Abre conexões com DriverManager (único ponto de acesso ao driver)
  InicializadorBanco.java       Cria e povoa o esquema na primeira execução (Statement)
  dao/                          Um DAO por entidade: SQL escrito à mão em PreparedStatement
  model/                        Records com os dados de cada tabela/consulta
src/main/java/.../controller/
  CatalogoController.java       /v1/db: mercados, gestoras, índices, setores, ETFs, ativos,
                                composição, cotações, proventos
  InvestimentoController.java   /v1/db: investidores, carteiras, transações, posição, relatórios
  EtfController.java            /v1/etfs: painel de mercado (APIs externas + banco)
src/main/java/.../handler/
  TradutorErroBanco.java        Converte SQLSTATE/restrição violada em mensagem HTTP legível
src/main/resources/static/
  banco.html, js/banco.js       Interface de cadastro e consulta
  index.html, js/app.js         Painel de mercado
```
