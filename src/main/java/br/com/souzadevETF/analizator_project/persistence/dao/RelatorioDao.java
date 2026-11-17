package br.com.souzadevETF.analizator_project.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;
import br.com.souzadevETF.analizator_project.persistence.ConnectionFactory;
import br.com.souzadevETF.analizator_project.persistence.Jdbc;
import br.com.souzadevETF.analizator_project.persistence.model.ExposicaoSetorial;
import br.com.souzadevETF.analizator_project.persistence.model.PatrimonioInvestidor;
import br.com.souzadevETF.analizator_project.persistence.model.ProventoRecebido;
import br.com.souzadevETF.analizator_project.persistence.model.ResumoGestora;
import br.com.souzadevETF.analizator_project.persistence.model.SobreposicaoEtfs;
import lombok.RequiredArgsConstructor;

/** Consultas analíticas (junções múltiplas, agregação, janelas, LATERAL). */
@Repository
@RequiredArgsConstructor
public class RelatorioDao {

	/** Carteira → posição em ETF → composição → ativo → setor. */
	private static final String SQL_EXPOSICAO_SETORIAL = """
			SELECT COALESCE(s.nome, 'Não classificado') AS setor,
			       ROUND(SUM(p.valor_mercado * c.peso_percentual / 100), 2) AS exposicao,
			       ROUND(100 * SUM(p.valor_mercado * c.peso_percentual / 100)
			             / NULLIF(SUM(SUM(p.valor_mercado * c.peso_percentual / 100)) OVER (), 0), 2)
			             AS percentual
			  FROM vw_posicao_carteira p
			  JOIN composicao c ON c.id_etf = p.id_etf
			                   AND c.data_referencia = (SELECT MAX(data_referencia)
			                                              FROM composicao WHERE id_etf = p.id_etf)
			  JOIN ativo a      ON a.id_ativo = c.id_ativo
			  LEFT JOIN setor s ON s.id_setor = a.id_setor
			 WHERE p.id_carteira = ?
			 GROUP BY s.nome
			 ORDER BY exposicao DESC
			""";

	private static final String SQL_SOBREPOSICAO = """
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
			HAVING COUNT(*) >= ?
			 ORDER BY sobreposicao_percentual DESC, e1.ticker, e2.ticker
			""";

	private static final String SQL_PATRIMONIO = """
			SELECT i.id_investidor, i.nome AS investidor, m.moeda,
			       COUNT(DISTINCT c.id_carteira) AS carteiras,
			       SUM(p.valor_mercado) AS patrimonio
			  FROM investidor i
			  JOIN carteira c            ON c.id_investidor = i.id_investidor
			  JOIN vw_posicao_carteira p ON p.id_carteira = c.id_carteira
			  JOIN mercado m             ON m.sigla = p.sigla_mercado
			 GROUP BY i.id_investidor, i.nome, m.moeda
			 ORDER BY i.nome, m.moeda
			""";

	private static final String SQL_RESUMO_GESTORAS = """
			SELECT g.nome AS gestora, COUNT(e.id_etf) AS quantidade_etfs,
			       ROUND(AVG(e.taxa_administracao), 3) AS taxa_media,
			       STRING_AGG(DISTINCT COALESCE(i.nome, 'Gestão ativa'), ', ') AS indices
			  FROM gestora g
			  LEFT JOIN etf e               ON e.id_gestora = g.id_gestora
			  LEFT JOIN indice_referencia i ON i.id_indice = e.id_indice
			 GROUP BY g.nome
			 ORDER BY quantidade_etfs DESC, g.nome
			""";

	/** Cotas em custódia na véspera da data-com × valor por cota. */
	private static final String SQL_PROVENTOS_RECEBIDOS = """
			SELECT i.nome AS investidor, c.nome AS carteira, e.ticker, p.data_com,
			       p.valor_por_cota, saldo.quantidade,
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
			 WHERE p.data_com >= CURRENT_DATE - CAST(? AS INTEGER) * INTERVAL '1 month'
			   AND saldo.quantidade > 0
			 ORDER BY p.data_com DESC, i.nome, c.nome
			""";

	private final ConnectionFactory connectionFactory;

	public List<ExposicaoSetorial> exposicaoSetorial(int idCarteira) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXPOSICAO_SETORIAL)) {
			ps.setInt(1, idCarteira);
			try (ResultSet rs = ps.executeQuery()) {
				List<ExposicaoSetorial> linhas = new ArrayList<>();
				while (rs.next()) {
					linhas.add(new ExposicaoSetorial(
							rs.getString("setor"), rs.getBigDecimal("exposicao"), rs.getBigDecimal("percentual")));
				}
				return linhas;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public List<SobreposicaoEtfs> sobreposicao(int minimoAtivosEmComum) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_SOBREPOSICAO)) {
			ps.setInt(1, minimoAtivosEmComum);
			try (ResultSet rs = ps.executeQuery()) {
				List<SobreposicaoEtfs> linhas = new ArrayList<>();
				while (rs.next()) {
					linhas.add(new SobreposicaoEtfs(
							rs.getString("etf_1"),
							rs.getString("etf_2"),
							rs.getInt("ativos_em_comum"),
							rs.getBigDecimal("sobreposicao_percentual")));
				}
				return linhas;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public List<PatrimonioInvestidor> patrimonio() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_PATRIMONIO);
				ResultSet rs = ps.executeQuery()) {
			List<PatrimonioInvestidor> linhas = new ArrayList<>();
			while (rs.next()) {
				linhas.add(new PatrimonioInvestidor(
						rs.getInt("id_investidor"),
						rs.getString("investidor"),
						rs.getString("moeda"),
						rs.getInt("carteiras"),
						rs.getBigDecimal("patrimonio")));
			}
			return linhas;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public List<ResumoGestora> resumoGestoras() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_RESUMO_GESTORAS);
				ResultSet rs = ps.executeQuery()) {
			List<ResumoGestora> linhas = new ArrayList<>();
			while (rs.next()) {
				linhas.add(new ResumoGestora(
						rs.getString("gestora"),
						rs.getInt("quantidade_etfs"),
						rs.getBigDecimal("taxa_media"),
						rs.getString("indices")));
			}
			return linhas;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public List<ProventoRecebido> proventosRecebidos(int meses) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_PROVENTOS_RECEBIDOS)) {
			ps.setInt(1, meses);
			try (ResultSet rs = ps.executeQuery()) {
				List<ProventoRecebido> linhas = new ArrayList<>();
				while (rs.next()) {
					linhas.add(new ProventoRecebido(
							rs.getString("investidor"),
							rs.getString("carteira"),
							rs.getString("ticker"),
							Jdbc.getDate(rs, "data_com"),
							rs.getBigDecimal("valor_por_cota"),
							rs.getBigDecimal("quantidade"),
							rs.getBigDecimal("valor_recebido")));
				}
				return linhas;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
