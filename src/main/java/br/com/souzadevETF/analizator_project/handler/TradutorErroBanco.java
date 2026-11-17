package br.com.souzadevETF.analizator_project.handler;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;

import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;

/**
 * Traduz o SQLSTATE e o nome da restrição violada em uma resposta legível.
 * Os nomes das restrições (pk_, uk_, fk_, ck_) vêm de 01_criacao.sql.
 */
final class TradutorErroBanco {

	record Traducao(HttpStatus status, String titulo, String mensagem) {
	}

	private static final Pattern RESTRICAO = Pattern.compile("\"((?:pk|uk|fk|ck)_[a-z_]+)\"");

	private static final Map<String, String> MENSAGENS = Map.ofEntries(
			Map.entry("uk_mercado_nome", "Já existe um mercado com esse nome."),
			Map.entry("uk_gestora_nome", "Já existe uma gestora com esse nome."),
			Map.entry("uk_gestora_identificador", "Já existe uma gestora com esse identificador de registro."),
			Map.entry("uk_indice_nome", "Já existe um índice com esse nome."),
			Map.entry("uk_etf_ticker", "Já existe um ETF com esse ticker nesse mercado."),
			Map.entry("uk_setor_nome", "Já existe um setor com esse nome."),
			Map.entry("uk_ativo_ticker", "Já existe um ativo com esse ticker nesse mercado."),
			Map.entry("pk_composicao", "Esse ativo já está na composição do ETF nessa data."),
			Map.entry("pk_cotacao", "Já existe cotação desse ETF nessa data."),
			Map.entry("uk_provento", "Já existe um provento desse tipo para o ETF nessa data-com."),
			Map.entry("uk_investidor_cpf", "Já existe um investidor com esse CPF."),
			Map.entry("uk_investidor_email", "Já existe um investidor com esse e-mail."),
			Map.entry("uk_carteira_nome", "Esse investidor já tem uma carteira com esse nome."),
			Map.entry("fk_etf_gestora", "Gestora inexistente — ou ela ainda administra ETFs e não pode ser excluída."),
			Map.entry("fk_etf_indice", "Índice de referência inexistente."),
			Map.entry("fk_etf_mercado", "Mercado inexistente."),
			Map.entry("fk_ativo_mercado", "Mercado inexistente."),
			Map.entry("fk_indice_mercado", "Mercado inexistente."),
			Map.entry("fk_ativo_setor", "Setor inexistente."),
			Map.entry("fk_composicao_ativo", "Ativo inexistente — ou ele faz parte de alguma composição e não pode ser excluído."),
			Map.entry("fk_composicao_etf", "ETF inexistente."),
			Map.entry("fk_cotacao_etf", "ETF inexistente."),
			Map.entry("fk_provento_etf", "ETF inexistente."),
			Map.entry("fk_carteira_investidor", "Investidor inexistente."),
			Map.entry("fk_transacao_carteira", "Carteira inexistente."),
			Map.entry("fk_transacao_etf", "ETF inexistente — ou ele já foi negociado em carteiras e não pode ser excluído."),
			Map.entry("ck_etf_ticker", "O ticker não pode ficar vazio."),
			Map.entry("ck_etf_taxa", "A taxa de administração deve estar entre 0 e 10 % a.a."),
			Map.entry("ck_ativo_tipo", "Tipo de ativo deve ser ACAO, TITULO ou OUTRO."),
			Map.entry("ck_acao_classe", "Classe da ação deve ser ON, PN, UNIT, ORD ou ADR."),
			Map.entry("ck_acao_cnpj", "O CNPJ deve ter 14 dígitos."),
			Map.entry("ck_titulo_indexador", "Indexador deve ser PRE, SELIC, IPCA, CDI ou IGPM."),
			Map.entry("ck_titulo_taxa", "A taxa do título não pode ser negativa."),
			Map.entry("ck_composicao_peso", "O peso deve ser maior que 0 e no máximo 100 %."),
			Map.entry("ck_cotacao_valores", "Preços da cotação devem ser positivos."),
			Map.entry("ck_cotacao_faixa", "A cotação é incoerente: abertura e fechamento devem ficar entre a mínima e a máxima."),
			Map.entry("ck_cotacao_volume", "O volume não pode ser negativo."),
			Map.entry("ck_provento_tipo", "Tipo de provento deve ser DIVIDENDO, RENDIMENTO ou JCP."),
			Map.entry("ck_provento_valor", "O valor por cota deve ser positivo."),
			Map.entry("ck_provento_datas", "A data de pagamento não pode ser anterior à data-com."),
			Map.entry("ck_investidor_cpf", "O CPF deve ter 11 dígitos."),
			Map.entry("ck_investidor_email", "E-mail inválido."),
			Map.entry("ck_investidor_perfil", "Perfil de risco deve ser CONSERVADOR, MODERADO ou ARROJADO."),
			Map.entry("ck_transacao_tipo", "Tipo de transação deve ser C (compra) ou V (venda)."),
			Map.entry("ck_transacao_quantidade", "A quantidade deve ser positiva."),
			Map.entry("ck_transacao_preco", "O preço unitário deve ser positivo."),
			Map.entry("ck_transacao_taxas", "As taxas não podem ser negativas."));

	private TradutorErroBanco() {
	}

	static Traducao traduzir(BancoDeDadosException ex) {
		String estado = ex.getSqlState() == null ? "" : ex.getSqlState();
		String mensagemBanco = primeiraLinha(ex.getMessage());
		String restricao = restricao(mensagemBanco);
		String amigavel = restricao == null ? null : MENSAGENS.get(restricao);

		if (ex.isFalhaDeConexao() || estado.startsWith("08")) {
			return new Traducao(HttpStatus.SERVICE_UNAVAILABLE, "Banco de dados indisponível",
					"Não foi possível conectar ao PostgreSQL (" + mensagemBanco
							+ "). Verifique DB_URL, DB_USER e DB_PASSWORD.");
		}
		return switch (estado) {
			case "23505" -> new Traducao(HttpStatus.CONFLICT, "Registro duplicado",
					amigavel != null ? amigavel : mensagemBanco);
			case "23503" -> new Traducao(HttpStatus.CONFLICT, "Violação de integridade referencial",
					amigavel != null ? amigavel : mensagemBanco);
			case "23502" -> new Traducao(HttpStatus.BAD_REQUEST, "Campo obrigatório ausente", mensagemBanco);
			// 23514: CHECK e gatilhos de regra de negócio; 23000: gatilho de especialização
			case "23514", "23000" -> new Traducao(HttpStatus.UNPROCESSABLE_ENTITY, "Regra de negócio violada",
					amigavel != null ? amigavel : mensagemBanco);
			default -> estado.startsWith("22")
					? new Traducao(HttpStatus.BAD_REQUEST, "Valor inválido", mensagemBanco)
					: new Traducao(HttpStatus.INTERNAL_SERVER_ERROR, "Erro no banco de dados", mensagemBanco);
		};
	}

	/** Remove o prefixo "ERROR:"/"ERRO:" e os detalhes (Where/Detail) do PostgreSQL. */
	private static String primeiraLinha(String mensagem) {
		if (mensagem == null) {
			return "Erro desconhecido no banco de dados";
		}
		String linha = mensagem.lines().findFirst().orElse(mensagem).trim();
		return linha.replaceFirst("^(ERROR|ERRO):\\s*", "");
	}

	private static String restricao(String mensagem) {
		Matcher m = RESTRICAO.matcher(mensagem);
		return m.find() ? m.group(1) : null;
	}
}
